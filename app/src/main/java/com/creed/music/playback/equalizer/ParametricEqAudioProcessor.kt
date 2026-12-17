package com.creed.music.playback.equalizer

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class EqFilterType {
    PK, // Peaking EQ
    LS, // Low Shelf
    HS  // High Shelf
}

data class EqBand(
    val freqHz: Float,
    val gainDb: Float,
    val q: Float,
    val type: EqFilterType = EqFilterType.PK
)

@OptIn(UnstableApi::class)
class ParametricEqAudioProcessor : BaseAudioProcessor() {

    private class BiquadState {
        var b0 = 1.0
        var b1 = 0.0
        var b2 = 0.0
        var a1 = 0.0
        var a2 = 0.0
        val x1 = DoubleArray(8)
        val x2 = DoubleArray(8)
        val y1 = DoubleArray(8)
        val y2 = DoubleArray(8)

        fun resetHistory() {
            x1.fill(0.0)
            x2.fill(0.0)
            y1.fill(0.0)
            y2.fill(0.0)
        }
    }

    @Volatile
    private var lastAppliedVersion = -1
    private var preampLinear = 1.0
    private var filters: List<BiquadState> = emptyList()
    private var loggedQueueOnce = false

    override fun isActive(): Boolean = true

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        Log.d(
            "AutoEqDebug",
            "onConfigure: sr=${inputAudioFormat.sampleRate} ch=${inputAudioFormat.channelCount} enc=${inputAudioFormat.encoding}"
        )
        if (inputAudioFormat == AudioFormat.NOT_SET) {
            return AudioFormat.NOT_SET
        }
        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT -> Unit
            else -> {
                Log.e("AutoEqDebug", "Unsupported encoding: ${inputAudioFormat.encoding}")
                throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
            }
        }
        lastAppliedVersion = -1
        loggedQueueOnce = false
        return AudioFormat(
            inputAudioFormat.sampleRate,
            inputAudioFormat.channelCount,
            C.ENCODING_PCM_16BIT
        )
    }

    private fun refreshCoefficientsIfNeeded(sampleRate: Int) {
        val currentVersion = AutoEqManager.dspVersion
        if (currentVersion == lastAppliedVersion) return
        lastAppliedVersion = currentVersion

        if (!AutoEqManager.dspEnabledSnapshot) {
            preampLinear = 1.0
            filters = emptyList()
            return
        }

        preampLinear = 10.0.pow(AutoEqManager.dspPreampSnapshot.toDouble() / 20.0)
        val activeBands = AutoEqManager.dspBandsSnapshot.filter { abs(it.gainDb) > 0.01f }
        val sr = sampleRate.coerceAtLeast(8000).toDouble()

        filters = activeBands.map { band ->
            val state = BiquadState()
            val fc = band.freqHz.toDouble().coerceIn(10.0, sr * 0.48)
            val gain = band.gainDb.toDouble()
            val q = band.q.toDouble().coerceIn(0.1, 20.0)

            val a = 10.0.pow(gain / 40.0)
            val w0 = 2.0 * PI * fc / sr
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * q)

            val b0: Double
            val b1: Double
            val b2: Double
            val a0: Double
            val a1: Double
            val a2: Double

            when (band.type) {
                EqFilterType.PK -> {
                    b0 = 1.0 + alpha * a
                    b1 = -2.0 * cosW0
                    b2 = 1.0 - alpha * a
                    a0 = 1.0 + alpha / a
                    a1 = -2.0 * cosW0
                    a2 = 1.0 - alpha / a
                }
                EqFilterType.LS -> {
                    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                    b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                    b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                    b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                    a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                    a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                    a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
                }
                EqFilterType.HS -> {
                    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                    b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                    b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                    b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                    a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                    a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                    a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
                }
            }

            state.b0 = b0 / a0
            state.b1 = b1 / a0
            state.b2 = b2 / a0
            state.a1 = a1 / a0
            state.a2 = a2 / a0
            state
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val pos = inputBuffer.position()
        val limit = inputBuffer.limit()
        val remainingBytes = limit - pos
        if (remainingBytes <= 0) return

        inputBuffer.order(ByteOrder.nativeOrder())
        val sampleRate = inputAudioFormat.sampleRate
        val channels = inputAudioFormat.channelCount.coerceIn(1, 8)
        val encoding = inputAudioFormat.encoding

        refreshCoefficientsIfNeeded(sampleRate)
        if (!loggedQueueOnce) {
            loggedQueueOnce = true
            Log.d(
                "AutoEqDebug",
                "queueInput active: enabled=${AutoEqManager.dspEnabledSnapshot} preamp=${AutoEqManager.dspPreampSnapshot} filters=${filters.size} enc=$encoding"
            )
        }

        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            else -> 4
        }
        val sampleCount = remainingBytes / bytesPerSample
        val outBuffer = replaceOutputBuffer(sampleCount * 2)

        val activeFilters = filters
        val pre = preampLinear
        val bypass = !AutoEqManager.dspEnabledSnapshot || (activeFilters.isEmpty() && abs(pre - 1.0) < 1e-6)

        var ch = 0
        for (i in 0 until sampleCount) {
            val rawSample = when (encoding) {
                C.ENCODING_PCM_16BIT -> inputBuffer.getShort().toDouble() / 32768.0
                C.ENCODING_PCM_24BIT -> {
                    val b0 = inputBuffer.get().toInt() and 0xFF
                    val b1 = inputBuffer.get().toInt() and 0xFF
                    val b2 = inputBuffer.get().toInt()
                    val sample24 = (b2 shl 16) or (b1 shl 8) or b0
                    sample24.toDouble() / 8388608.0
                }
                C.ENCODING_PCM_32BIT -> inputBuffer.getInt().toDouble() / 2147483648.0
                else -> inputBuffer.getFloat().toDouble()
            }

            val processed = if (bypass) {
                rawSample
            } else {
                var x = rawSample * pre
                for (f in activeFilters) {
                    val y = f.b0 * x + f.b1 * f.x1[ch] + f.b2 * f.x2[ch] - f.a1 * f.y1[ch] - f.a2 * f.y2[ch]
                    f.x2[ch] = f.x1[ch]
                    f.x1[ch] = x
                    f.y2[ch] = f.y1[ch]
                    f.y1[ch] = y
                    x = y
                }
                x.coerceIn(-1.0, 1.0)
            }

            val pcm16 = (processed * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            outBuffer.putShort(pcm16)
            ch++
            if (ch >= channels) ch = 0
        }

        inputBuffer.position(limit)
        outBuffer.flip()
    }

    override fun onFlush() {
        filters.forEach { it.resetHistory() }
    }

    override fun onReset() {
        filters = emptyList()
        lastAppliedVersion = -1
        loggedQueueOnce = false
    }
}
