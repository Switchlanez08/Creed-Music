package com.creed.music

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import com.creed.music.ui.theme.AppTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.UUID
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed class TrackDownloadState {
    data object NotDownloaded : TrackDownloadState()
    data object Queued : TrackDownloadState()
    data class Downloading(val progress: Float) : TrackDownloadState() // 0f..1f
    data object Downloaded : TrackDownloadState()
}

object DownloadManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueChannel = Channel<PlayingTrack>(Channel.UNLIMITED)
    private var appContext: Context? = null
    private var isWorkerRunning = false
    private val supportedExtensions = listOf("flac", "m4a", "mp3", "ogg", "opus", "wav", "audio")

    val trackStates = mutableStateMapOf<UUID, TrackDownloadState>()

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            AppSettingsManager.init(context.applicationContext)
            getAllStorageDirs().forEach { dir ->
                if (!dir.exists()) dir.mkdirs()
            }
            scanExistingDownloads()
        }
        if (!isWorkerRunning) {
            isWorkerRunning = true
            startQueueWorker()
        }
    }

    /** Internal device storage directory for offline audio. */
    fun getDeviceStorageDir(context: Context? = appContext): File? {
        val ctx = context?.applicationContext ?: return null
        return File(ctx.filesDir, "offline_audio").apply { if (!exists()) mkdirs() }
    }

    /** Removable SD card directory if mounted on this device, otherwise null. */
    fun getSdCardStorageDir(context: Context? = appContext): File? {
        val ctx = context?.applicationContext ?: return null
        val externalDirs = ctx.getExternalFilesDirs(null)
        val sdRoot = externalDirs.drop(1).firstOrNull { dir ->
            dir != null && runCatching {
                Environment.getExternalStorageState(dir) == Environment.MEDIA_MOUNTED
            }.getOrDefault(false)
        } ?: return null
        return File(sdRoot, "offline_audio").apply { if (!exists()) mkdirs() }
    }

    private fun getAllStorageDirs(): List<File> =
        listOfNotNull(getDeviceStorageDir(), getSdCardStorageDir())

    private fun getActiveTargetDir(): File? {
        return if (AppSettingsManager.useSdCardStorage) {
            getSdCardStorageDir() ?: getDeviceStorageDir()
        } else {
            getDeviceStorageDir()
        }
    }

    fun getAvailableFreeBytes(useSdCard: Boolean, context: Context? = appContext): Long {
        val dir = if (useSdCard) getSdCardStorageDir(context) else getDeviceStorageDir(context)
        if (dir == null || !dir.exists()) return 0L
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    private fun scanExistingDownloads() {
        getAllStorageDirs().forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.length() > 0L && file.extension in supportedExtensions) {
                    runCatching {
                        val id = UUID.fromString(file.nameWithoutExtension)
                        trackStates[id] = TrackDownloadState.Downloaded
                    }
                }
            }
        }
    }

    fun getLocalFile(trackId: UUID): File? {
        for (dir in getAllStorageDirs()) {
            for (ext in supportedExtensions) {
                val file = File(dir, "$trackId.$ext")
                if (file.exists() && file.length() > 0L) return file
            }
        }
        return null
    }

    fun getDownloadedFileSize(trackId: UUID): Long = getLocalFile(trackId)?.length() ?: 0L

    fun getDownloadedTrackIds(): List<UUID> =
        trackStates.filterValues { it is TrackDownloadState.Downloaded }.keys.toList()

    fun isDownloaded(trackId: UUID): Boolean =
        trackStates[trackId] is TrackDownloadState.Downloaded || getLocalFile(trackId) != null

    fun getState(trackId: UUID): TrackDownloadState =
        trackStates[trackId] ?: if (getLocalFile(trackId) != null) TrackDownloadState.Downloaded else TrackDownloadState.NotDownloaded

    fun enqueueTrack(track: PlayingTrack) {
        val ctx = appContext
        if (AppSettingsManager.mobileDataSaverEnabled) return
        val onCellular = ctx?.let { c ->
            runCatching {
                val cm =
                    c.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
                val caps = cm.getNetworkCapabilities(cm.activeNetwork)
                caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) == true &&
                        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI).not()
            }.getOrDefault(false)
        } ?: false
        if (onCellular && (!AppSettingsManager.mobileDataEnabled || !AppSettingsManager.mobileDataDownloadsEnabled)) {
            return
        }
        if (isDownloaded(track.id)) return
        val existing = trackStates[track.id]
        if (existing is TrackDownloadState.Queued || existing is TrackDownloadState.Downloading) return

        trackStates[track.id] = TrackDownloadState.Queued
        queueChannel.trySend(track)
    }

    fun enqueueTracks(tracks: List<PlayingTrack>) {
        tracks.forEach { enqueueTrack(it) }
    }

    fun deleteDownload(trackId: UUID) {
        getAllStorageDirs().forEach { dir ->
            for (ext in supportedExtensions) {
                File(dir, "$trackId.$ext").delete()
            }
            File(dir, "$trackId.part").delete()
        }
        trackStates.remove(trackId)
    }

    fun deleteDownloads(trackIds: List<UUID>) {
        trackIds.forEach { deleteDownload(it) }
    }

    private fun startQueueWorker() {
        scope.launch {
            for (track in queueChannel) {
                downloadSingleTrack(track)
            }
        }
    }

    private fun detectAudioExtension(header: ByteArray, length: Int, contentType: String?): String {
        if (length >= 4) {
            if (header[0] == 0x66.toByte() && header[1] == 0x4C.toByte() &&
                header[2] == 0x61.toByte() && header[3] == 0x43.toByte()
            ) return "flac"
            if (header[0] == 0x4F.toByte() && header[1] == 0x67.toByte() &&
                header[2] == 0x67.toByte() && header[3] == 0x53.toByte()
            ) return "ogg"
            if (header[0] == 0x49.toByte() && header[1] == 0x44.toByte() && header[2] == 0x33.toByte()) {
                return "mp3"
            }
        }
        if (length >= 8 &&
            header[4] == 0x66.toByte() && header[5] == 0x74.toByte() &&
            header[6] == 0x79.toByte() && header[7] == 0x70.toByte()
        ) {
            return "m4a"
        }
        val ct = contentType?.lowercase() ?: ""
        return when {
            "flac" in ct -> "flac"
            "mp4" in ct || "m4a" in ct || "aac" in ct || "alac" in ct -> "m4a"
            "mpeg" in ct || "mp3" in ct -> "mp3"
            "ogg" in ct || "opus" in ct -> "ogg"
            else -> "flac"
        }
    }

    private fun downloadSingleTrack(track: PlayingTrack) {
        val dir = getActiveTargetDir() ?: return
        if (getLocalFile(track.id) != null) {
            trackStates[track.id] = TrackDownloadState.Downloaded
            return
        }

        val streamUrl = JellyfinManager.getDownloadStreamUrl(track.id)
        if (streamUrl == null) {
            trackStates.remove(track.id)
            return
        }

        val partFile = File(dir, "${track.id}.part")
        trackStates[track.id] = TrackDownloadState.Downloading(0.02f)

        try {
            val token = JellyfinManager.api?.accessToken
            val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                requestMethod = "GET"
                if (!token.isNullOrBlank()) {
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", "MediaBrowser Token=\"$token\"")
                }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull()
                android.util.Log.e("DownloadManager", "Download HTTP $code for ${track.title}: $errBody")
                conn.disconnect()
                partFile.delete()
                trackStates.remove(track.id)
                return
            }

            val totalBytes = conn.contentLengthLong
            val contentType = conn.contentType
            val targetBitrate = AppSettingsManager.resolveDownloadBitrate() ?: 256_000
            val estimatedTranscodeBytes = ((targetBitrate.toLong() / 8L) * 210L).coerceAtLeast(1_500_000L)
            var downloadedBytes = 0L
            var detectedExt = "flac"
            var headerChecked = false
            var lastUiUpdateMs = 0L
            var lastUiProgress = 0f

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        if (!headerChecked && read > 0) {
                            detectedExt = detectAudioExtension(buffer, read, contentType)
                            headerChecked = true
                        }
                        output.write(buffer, 0, read)
                        downloadedBytes += read

                        val pct = if (totalBytes > 0L) {
                            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 0.99f)
                        } else {
                            // Transcoded chunked stream has no Content-Length; smoothly estimate progress
                            val ratio = downloadedBytes.toFloat() / (downloadedBytes.toFloat() + estimatedTranscodeBytes * 0.35f)
                            ratio.coerceIn(0.04f, 0.95f)
                        }

                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdateMs >= 180L && (pct - lastUiProgress) >= 0.015f) {
                            lastUiUpdateMs = now
                            lastUiProgress = pct
                            trackStates[track.id] = TrackDownloadState.Downloading(pct)
                        }
                    }
                    output.flush()
                }
            }
            conn.disconnect()
            val finalFile = File(dir, "${track.id}.$detectedExt")
            if (partFile.exists() && partFile.length() > 0L) {
                partFile.renameTo(finalFile)
                trackStates[track.id] = TrackDownloadState.Downloaded
            } else {
                partFile.delete()
                trackStates.remove(track.id)
            }
        } catch (e: Throwable) {
            android.util.Log.e("DownloadManager", "Failed downloading ${track.title}", e)
            partFile.delete()
            trackStates.remove(track.id)
        }
    }
}
/**
• Queued / Downloading: Thick clockwise circular progress ring
•
• Downloaded: Solid circle with downward arrow cutout
 */
@Composable
fun TrackDownloadBadge(
    trackId: UUID,
    tintColor: Color = Color.Unspecified,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val actualTintColor = if (tintColor == Color.Unspecified) colors.faintInk else tintColor
    val state = DownloadManager.trackStates[trackId]
        ?: if (DownloadManager.isDownloaded(trackId)) TrackDownloadState.Downloaded else TrackDownloadState.NotDownloaded
    if (state is TrackDownloadState.NotDownloaded) return
    when (state) {

        is TrackDownloadState.Queued,
        is TrackDownloadState.Downloading -> {
        val progress = (state as? TrackDownloadState.Downloading)?.progress ?: 0f
        Canvas(modifier = modifier.size(18.dp)) {
            val strokeW = 3.dp.toPx()
            val diameter = size.minDimension - strokeW
            val topLeft = Offset(strokeW / 2f, strokeW / 2f)
            drawArc(
                color = actualTintColor.copy(alpha = 0.35f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = strokeW)
            )
            if (progress > 0f) {
                drawArc(
                    color = actualTintColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                )
            }
        }
    }
        is TrackDownloadState.Downloaded -> {
        Canvas(
            modifier = modifier
                .size(18.dp)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            val r = size.minDimension / 2f
            drawCircle(color = actualTintColor, radius = r)
            val strokeW = 1.8.dp.toPx()
            val topY = center.y - r * 0.42f
            val bottomY = center.y + r * 0.40f
            val wingX = r * 0.34f
            val wingY = center.y + r * 0.06f
            drawLine(
                color = Color.Transparent,
                start = Offset(center.x, topY),
                end = Offset(center.x, bottomY - 0.5.dp.toPx()),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Clear
            )
            drawLine(
                color = Color.Transparent,
                start = Offset(center.x - wingX, wingY),
                end = Offset(center.x, bottomY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Clear
            )
            drawLine(
                color = Color.Transparent,
                start = Offset(center.x + wingX, wingY),
                end = Offset(center.x, bottomY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Clear
            )
        }
    }
        else -> Unit
    }
}
