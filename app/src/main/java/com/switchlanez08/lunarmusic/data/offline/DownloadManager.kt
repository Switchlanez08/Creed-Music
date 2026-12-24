package com.switchlanez08.lunarmusic

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.switchlanez08.lunarmusic.ui.theme.AppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.UUID
import org.json.JSONObject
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
    private val activeMotionCoverDownloads = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    val trackStates = mutableStateMapOf<UUID, TrackDownloadState>()
    val downloadedTracks = mutableStateMapOf<UUID, PlayingTrack>()
    val downloadOrderMs = mutableStateMapOf<UUID, Long>()

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            AppSettingsManager.init(context.applicationContext)
            getAllStorageDirs().forEach { dir ->
                if (!dir.exists()) dir.mkdirs()
            }
            getOfflineLyricsDir()?.mkdirs()
            getOfflineMotionCoversDir()?.mkdirs()
            getOfflineArtworkDir()?.mkdirs()
            getOfflineAlbumsDir()?.mkdirs()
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

    private fun getOfflineLyricsDir(context: Context? = appContext): File? {
        val ctx = context?.applicationContext ?: return null
        return File(ctx.filesDir, "offline_lyrics").apply { if (!exists()) mkdirs() }
    }

    private fun getOfflineMotionCoversDir(context: Context? = appContext): File? {
        val ctx = context?.applicationContext ?: return null
        return File(ctx.filesDir, "offline_motion_covers").apply { if (!exists()) mkdirs() }
    }

    private fun getOfflineArtworkDir(context: Context? = appContext): File? {
        val ctx = context?.applicationContext ?: return null
        return File(ctx.filesDir, "offline_artwork").apply { if (!exists()) mkdirs() }
    }

    private fun getOfflineAlbumsDir(context: Context? = appContext): File? {
        val ctx = context?.applicationContext ?: return null
        return File(ctx.filesDir, "offline_albums").apply { if (!exists()) mkdirs() }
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
        val legacyIds = mutableListOf<UUID>()
        getAllStorageDirs().forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.length() > 0L && file.extension in supportedExtensions) {
                    runCatching {
                        val id = UUID.fromString(file.nameWithoutExtension)
                        trackStates[id] = TrackDownloadState.Downloaded
                        val metaFile = File(dir, "$id.json")
                        val parsed = readMetadataFile(metaFile, id)
                        if (parsed != null) {
                            downloadedTracks[id] = parsed.first
                            downloadOrderMs[id] = parsed.second
                        } else {
                            downloadOrderMs[id] = file.lastModified()
                            legacyIds.add(id)
                        }
                    }
                }
            }
        }
        if (legacyIds.isNotEmpty()) {
            scope.launch {
                hydrateLegacyDownloads(legacyIds)
            }
        }
    }

    private suspend fun hydrateLegacyDownloads(ids: List<UUID>) {
        val localRoomById = if (LibrarySyncManager.isReady()) {
            LibrarySyncManager.dao().getAllTracksOnce().associateBy { it.id.lowercase() }
        } else emptyMap()

        for (id in ids) {
            if (downloadedTracks.containsKey(id)) continue
            val entity = localRoomById[id.toString().lowercase()]
            val track = if (entity != null) {
                PlayingTrack(
                    id = id,
                    title = entity.title,
                    artist = entity.artist,
                    albumTitle = entity.albumTitle,
                    albumId = entity.albumId.takeIf { it.isNotBlank() }?.let { runCatching { UUID.fromString(it) }.getOrNull() },
                    discNumber = entity.discNumber,
                    trackNumber = entity.trackNumber,
                    imageUrl = entity.imageUrl,
                    isLossless = entity.isLossless,
                    losslessLabel = entity.losslessLabel,
                    isExplicit = entity.isExplicit
                )
            } else {
                PlayingTrack(
                    id = id,
                    title = "Downloaded Track",
                    artist = "Unknown Artist",
                    albumTitle = "Downloads",
                    imageUrl = null
                )
            }
            val audioDir = getLocalFile(id)?.parentFile ?: getActiveTargetDir()
            if (audioDir != null) {
                writeMetadataFile(File(audioDir, "$id.json"), track, downloadOrderMs[id] ?: System.currentTimeMillis())
            }
            downloadedTracks[id] = track
            downloadCompanionAssets(track)
        }
    }

    private fun writeMetadataFile(file: File, track: PlayingTrack, downloadedAtMs: Long) {
        runCatching {
            val obj = JSONObject().apply {
                put("id", track.id.toString())
                put("title", track.title)
                put("artist", track.artist)
                put("albumTitle", track.albumTitle)
                put("albumId", track.albumId?.toString() ?: "")
                put("discNumber", track.discNumber)
                put("trackNumber", track.trackNumber)
                put("imageUrl", track.imageUrl ?: "")
                put("isLossless", track.isLossless)
                put("losslessLabel", track.losslessLabel ?: "")
                put("audioDetails", track.audioDetails ?: "")
                put("isExplicit", track.isExplicit)
                put("isVideo", track.isVideo)
                put("downloadedAtMs", downloadedAtMs)
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(obj.toString(), Charsets.UTF_8)
            tmp.renameTo(file)
        }
    }

    private fun readMetadataFile(file: File, expectedId: UUID): Pair<PlayingTrack, Long>? {
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val albumIdStr = obj.optString("albumId").takeIf { it.isNotBlank() }
            val albumId = albumIdStr?.let { runCatching { UUID.fromString(it) }.getOrNull() }
            val coverKey = (albumId ?: expectedId).toString().lowercase()
            val offlineArtFile = getOfflineArtworkDir()?.let { File(it, "$coverKey.jpg") }
                ?.takeIf { it.exists() && it.length() > 0L }
            val resolvedImageUrl = offlineArtFile?.let { fileToShareableUri(it) }
                ?: obj.optString("imageUrl").takeIf { it.isNotBlank() }
            val savedAlbum = albumId?.let { getOfflineAlbumDetail(it) }

            val track = PlayingTrack(
                id = expectedId,
                title = obj.optString("title", "Unknown Track"),
                artist = savedAlbum?.artistName?.takeIf { it.isNotBlank() }
                    ?: obj.optString("artist", "Unknown Artist"),
                albumTitle = savedAlbum?.title?.takeIf { it.isNotBlank() }
                    ?: obj.optString("albumTitle", "Single"),
                albumId = albumId,
                discNumber = obj.optInt("discNumber", 1),
                trackNumber = obj.optInt("trackNumber", 1),
                imageUrl = resolvedImageUrl,
                isLossless = obj.optBoolean("isLossless", false),
                losslessLabel = obj.optString("losslessLabel").takeIf { it.isNotBlank() },
                audioDetails = obj.optString("audioDetails").takeIf { it.isNotBlank() },
                isExplicit = obj.optBoolean("isExplicit", false),
                isVideo = obj.optBoolean("isVideo", false)
            )
            val ts = obj.optLong("downloadedAtMs", file.lastModified())
            track to ts
        }.getOrNull()
    }

    private fun fileToShareableUri(file: File): String {
        val ctx = appContext ?: return Uri.fromFile(file).toString()
        return runCatching {
            androidx.core.content.FileProvider.getUriForFile(
                ctx,
                "${ctx.packageName}.fileprovider",
                file
            ).also { uri ->
                listOf(
                    "com.google.android.projection.gearhead",
                    "com.google.android.gms",
                    "com.google.android.autosimulator"
                ).forEach { pkg ->
                    runCatching {
                        ctx.grantUriPermission(
                            pkg,
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                }
            }.toString()
        }.getOrElse { Uri.fromFile(file).toString() }
    }

    fun getOfflineTrack(trackId: UUID): PlayingTrack? = downloadedTracks[trackId]

    fun getOfflineAlbumDetail(albumId: UUID): JellyfinAlbumDetail? {
        val dir = getOfflineAlbumsDir() ?: return null
        val file = File(dir, "${albumId.toString().lowercase()}.json")
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val coverKey = albumId.toString().lowercase()
            val offlineArtFile = getOfflineArtworkDir()?.let { File(it, "$coverKey.jpg") }?.takeIf { it.exists() && it.length() > 0L }
            val resolvedImageUrl = offlineArtFile?.let { fileToShareableUri(it) }
                ?: obj.optString("imageUrl").takeIf { it.isNotBlank() }

            val tracksArr = obj.optJSONArray("tracks") ?: org.json.JSONArray()
            val tracks = mutableListOf<JellyfinTrack>()
            for (i in 0 until tracksArr.length()) {
                val tObj = tracksArr.optJSONObject(i) ?: continue
                val tid = runCatching { UUID.fromString(tObj.getString("id")) }.getOrNull() ?: continue
                tracks.add(
                    JellyfinTrack(
                        id = tid,
                        discNumber = tObj.optInt("discNumber", 1),
                        trackNumber = tObj.optInt("trackNumber", i + 1),
                        title = tObj.optString("title", "Unknown Track"),
                        artist = tObj.optString("artist", "Unknown Artist"),
                        isLossless = tObj.optBoolean("isLossless", false),
                        losslessLabel = tObj.optString("losslessLabel").takeIf { it.isNotBlank() },
                        isExplicit = tObj.optBoolean("isExplicit", false),
                        isPopular = tObj.optBoolean("isPopular", false)
                    )
                )
            }

            JellyfinAlbumDetail(
                id = albumId,
                title = obj.optString("title", "Unknown Album"),
                artistName = obj.optString("artistName", "Unknown Artist"),
                artistId = obj.optString("artistId").takeIf { it.isNotBlank() }?.let { runCatching { UUID.fromString(it) }.getOrNull() },
                genreAndYear = obj.optString("genreAndYear", "Music"),
                isLossless = obj.optBoolean("isLossless", false),
                losslessLabel = obj.optString("losslessLabel").takeIf { it.isNotBlank() },
                isExplicit = obj.optBoolean("isExplicit", false),
                isFavorite = obj.optBoolean("isFavorite", false),
                isEssential = obj.optBoolean("isEssential", false),
                description = obj.optString("description", ""),
                imageUrl = resolvedImageUrl,
                releaseDateText = obj.optString("releaseDateText").takeIf { it.isNotBlank() },
                summaryText = obj.optString("summaryText", ""),
                copyrightText = obj.optString("copyrightText").takeIf { it.isNotBlank() },
                tracks = tracks
            )
        }.getOrNull()
    }

    private suspend fun saveOfflineAlbumMetadata(albumId: UUID) {
        val dir = getOfflineAlbumsDir() ?: return
        val key = albumId.toString().lowercase()
        val file = File(dir, "$key.json")
        if (file.exists() && file.length() > 0L) return

        val detail = JellyfinManager.getAlbumDetails(albumId, forceNetwork = false)
            ?: JellyfinManager.getAlbumDetails(albumId, forceNetwork = true)
            ?: JellyfinManager.getInstantLocalAlbumDetail(albumId)
            ?: return

        runCatching {
            val tracksArr = org.json.JSONArray()
            detail.tracks.forEach { t ->
                tracksArr.put(
                    JSONObject().apply {
                        put("id", t.id.toString())
                        put("discNumber", t.discNumber)
                        put("trackNumber", t.trackNumber)
                        put("title", t.title)
                        put("artist", t.artist)
                        put("isLossless", t.isLossless)
                        put("losslessLabel", t.losslessLabel ?: "")
                        put("isExplicit", t.isExplicit)
                        put("isPopular", t.isPopular)
                    }
                )
            }
            val obj = JSONObject().apply {
                put("id", detail.id.toString())
                put("title", detail.title)
                put("artistName", detail.artistName)
                put("artistId", detail.artistId?.toString() ?: "")
                put("genreAndYear", detail.genreAndYear)
                put("isLossless", detail.isLossless)
                put("losslessLabel", detail.losslessLabel ?: "")
                put("isExplicit", detail.isExplicit)
                put("isFavorite", detail.isFavorite)
                put("isEssential", detail.isEssential)
                put("description", detail.description)
                put("imageUrl", detail.imageUrl ?: "")
                put("releaseDateText", detail.releaseDateText ?: "")
                put("summaryText", detail.summaryText)
                put("copyrightText", detail.copyrightText ?: "")
                put("tracks", tracksArr)
            }
            val tmp = File(dir, "$key.json.tmp")
            tmp.writeText(obj.toString(), Charsets.UTF_8)
            tmp.renameTo(file)
        }
    }

    /** Returns Pair(rawContent, extension "ttml" | "lrc" | "json") if saved offline. */
    fun getOfflineLyrics(trackId: UUID): Pair<String, String>? {
        val dir = getOfflineLyricsDir() ?: return null
        for (ext in listOf("ttml", "lrc", "json")) {
            val f = File(dir, "$trackId.$ext")
            if (f.exists() && f.length() > 0L) {
                val text = runCatching { f.readText(Charsets.UTF_8) }.getOrNull()
                if (!text.isNullOrBlank()) return text to ext
            }
        }
        return null
    }

    /** Returns local offline MP4 file for an album/item ID if downloaded. */
    fun getOfflineMotionCoverFile(itemId: String): File? {
        val dir = getOfflineMotionCoversDir() ?: return null
        val clean = itemId.trim().lowercase()
        val f = File(dir, "$clean.mp4")
        if (f.exists() && f.length() > 0L) return f
        // Also match if any downloaded track belonging to this albumId has an offline motion cover
        val matchingAlbumId = downloadedTracks.values.firstOrNull {
            it.id.toString().equals(clean, ignoreCase = true) ||
                    it.albumId?.toString().equals(clean, ignoreCase = true)
        }?.albumId?.toString()?.lowercase()
        if (matchingAlbumId != null) {
            val albumFile = File(dir, "$matchingAlbumId.mp4")
            if (albumFile.exists() && albumFile.length() > 0L) return albumFile
        }
        return null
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
        val removedTrack = downloadedTracks.remove(trackId)
        downloadOrderMs.remove(trackId)
        getAllStorageDirs().forEach { dir ->
            for (ext in supportedExtensions) {
                File(dir, "$trackId.$ext").delete()
            }
            File(dir, "$trackId.part").delete()
            File(dir, "$trackId.json").delete()
        }
        getOfflineLyricsDir()?.let { dir ->
            for (ext in listOf("ttml", "lrc", "json")) {
                File(dir, "$trackId.$ext").delete()
            }
        }
        val coverKey = (removedTrack?.albumId ?: trackId).toString().lowercase()
        val stillUsedByOtherTrack = downloadedTracks.values.any {
            (it.albumId ?: it.id).toString().equals(coverKey, ignoreCase = true)
        }
        if (!stillUsedByOtherTrack) {
            getOfflineMotionCoversDir()?.let { File(it, "$coverKey.mp4").delete() }
            getOfflineArtworkDir()?.let { File(it, "$coverKey.jpg").delete() }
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

    private suspend fun downloadCompanionAssets(track: PlayingTrack) {
        val baseUrl = JellyfinManager.api?.baseUrl?.trimEnd('/') ?: return
        val token = JellyfinManager.api?.accessToken ?: return

        // 1. Download synced lyrics (.ttml first, fallback to Jellyfin /Audio/{id}/Lyrics)
        getOfflineLyricsDir()?.let { lyricsDir ->
            val alreadyHasLyrics = listOf("ttml", "lrc", "json").any {
                val f = File(lyricsDir, "${track.id}.$it")
                f.exists() && f.length() > 0L
            }
            if (!alreadyHasLyrics) {
                val savedTtml = runCatching {
                    val conn = (URL("$baseUrl/TtmlLyrics/${track.id}?api_key=$token").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 5_000
                        readTimeout = 8_000
                    }
                    val code = conn.responseCode
                    val body = if (code in 200..299) conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else null
                    conn.disconnect()
                    if (!body.isNullOrBlank()) {
                        File(lyricsDir, "${track.id}.ttml").writeText(body, Charsets.UTF_8)
                        true
                    } else false
                }.getOrDefault(false)

                if (!savedTtml) {
                    runCatching {
                        val conn = (URL("$baseUrl/Audio/${track.id}/Lyrics").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            setRequestProperty("X-Emby-Token", token)
                            setRequestProperty("Authorization", "MediaBrowser Token=\"$token\"")
                            setRequestProperty("Accept", "application/json, text/plain")
                            connectTimeout = 5_000
                            readTimeout = 8_000
                        }
                        val code = conn.responseCode
                        val body = if (code in 200..299) conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else null
                        conn.disconnect()
                        if (!body.isNullOrBlank()) {
                            val ext = if (body.trimStart().startsWith("{")) "json" else "lrc"
                            File(lyricsDir, "${track.id}.$ext").writeText(body, Charsets.UTF_8)
                        }
                    }
                }
            }
        }

        track.albumId?.let { saveOfflineAlbumMetadata(it) }

        val coverItemId = (track.albumId ?: track.id).toString().lowercase()

        // 2. Download static cover art once per album/track for offline display
        getOfflineArtworkDir()?.let { artDir ->
            val artFile = File(artDir, "$coverItemId.jpg")
            if (!artFile.exists() || artFile.length() == 0L) {
                val artUrl = track.imageUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
                    ?: "$baseUrl/Items/$coverItemId/Images/Primary?maxWidth=800&quality=90&api_key=$token"
                runCatching {
                    val conn = (URL(artUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 6_000
                        readTimeout = 10_000
                    }
                    if (conn.responseCode in 200..299) {
                        val tmp = File(artDir, "$coverItemId.jpg.tmp")
                        conn.inputStream.use { input ->
                            FileOutputStream(tmp).use { output -> input.copyTo(output) }
                        }
                        if (tmp.length() > 0L) tmp.renameTo(artFile) else tmp.delete()
                    }
                    conn.disconnect()
                }
            }
        }

        // 3. Download animated cover MP4 once per album/track into persistent offline storage (if enabled)
        if (AppSettingsManager.downloadAnimatedCovers) getOfflineMotionCoversDir()?.let { motionDir ->
            val mp4File = File(motionDir, "$coverItemId.mp4")
            if ((!mp4File.exists() || mp4File.length() == 0L) && activeMotionCoverDownloads.add(coverItemId)) {
                try {
                    val motionUrl = "$baseUrl/MotionCover/$coverItemId"
                    val conn = (URL(motionUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 6_000
                        readTimeout = 20_000
                    }
                    if (conn.responseCode in 200..299) {
                        val tmp = File(motionDir, "$coverItemId.mp4.tmp")
                        conn.inputStream.use { input ->
                            FileOutputStream(tmp).use { output -> input.copyTo(output) }
                        }
                        if (tmp.length() > 0L) {
                            tmp.renameTo(mp4File)
                        } else {
                            tmp.delete()
                        }
                    }
                    conn.disconnect()
                } catch (_: Throwable) {
                } finally {
                    activeMotionCoverDownloads.remove(coverItemId)
                }
            }
        }
    }

    private suspend fun downloadSingleTrack(track: PlayingTrack) {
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

        var detectedExt = "flac"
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
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    val errBody = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull()
                    android.util.Log.e("DownloadManager", "Download HTTP $code for ${track.title}: $errBody")
                    partFile.delete()
                    trackStates.remove(track.id)
                    return
                }

                val totalBytes = conn.contentLengthLong
                val contentType = conn.contentType
                val targetBitrate = AppSettingsManager.resolveDownloadBitrate() ?: 256_000
                val estimatedTranscodeBytes = ((targetBitrate.toLong() / 8L) * 210L).coerceAtLeast(1_500_000L)
                var downloadedBytes = 0L
                var headerChecked = false
                var lastUiUpdateMs = 0L
                var lastUiProgress = 0f

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val active = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive != false
                            if (!active) break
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
            } finally {
                runCatching { conn.disconnect() }
            }
            val finalFile = File(dir, "${track.id}.$detectedExt")
            if (partFile.exists() && partFile.length() > 0L) {
                partFile.renameTo(finalFile)

                // Enrich audio details & albumId from local Room/cache if missing before writing sidecar
                val cachedRoom = if (LibrarySyncManager.isReady()) {
                    LibrarySyncManager.dao().getAllTracksOnce()
                        .firstOrNull { it.id.equals(track.id.toString(), ignoreCase = true) }
                } else null
                val resolvedAlbumId = track.albumId
                    ?: cachedRoom?.albumId?.takeIf { it.isNotBlank() }?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                val detailsPair = JellyfinManager.getTrackAudioDetails(track.id)
                val isLossyFile = detectedExt.lowercase() in listOf("mp3", "ogg", "opus")
                val enrichedTrack = track.copy(
                    albumId = resolvedAlbumId,
                    discNumber = if (track.discNumber > 1) track.discNumber else (cachedRoom?.discNumber ?: 1),
                    trackNumber = if (track.trackNumber > 1) track.trackNumber else (cachedRoom?.trackNumber ?: 1),
                    isLossless = if (isLossyFile) false else (track.isLossless || cachedRoom?.isLossless == true),
                    losslessLabel = if (isLossyFile) "High Quality" else (track.losslessLabel ?: detailsPair?.first ?: cachedRoom?.losslessLabel),
                    audioDetails = track.audioDetails ?: detailsPair?.second,
                    isExplicit = track.isExplicit || (cachedRoom?.isExplicit == true)
                )

                downloadCompanionAssets(enrichedTrack)

                val savedAlbum = enrichedTrack.albumId?.let { getOfflineAlbumDetail(it) }
                val coverKey = (enrichedTrack.albumId ?: enrichedTrack.id).toString().lowercase()
                val offlineArtFile = getOfflineArtworkDir()?.let { File(it, "$coverKey.jpg") }
                    ?.takeIf { it.exists() && it.length() > 0L }
                val finalTrack = enrichedTrack.copy(
                    artist = savedAlbum?.artistName?.takeIf { it.isNotBlank() } ?: enrichedTrack.artist,
                    albumTitle = savedAlbum?.title?.takeIf { it.isNotBlank() } ?: enrichedTrack.albumTitle,
                    imageUrl = offlineArtFile?.let { fileToShareableUri(it) } ?: enrichedTrack.imageUrl
                )

                val nowMs = System.currentTimeMillis()
                writeMetadataFile(File(dir, "${track.id}.json"), finalTrack, nowMs)
                downloadedTracks[track.id] = finalTrack
                downloadOrderMs[track.id] = nowMs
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
