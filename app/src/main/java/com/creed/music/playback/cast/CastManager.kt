package com.creed.music

import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class CastProtocol(val label: String) {
    CREED_CAST("Creed Cast"),
    JELLYFIN_REMOTE("Jellyfin Remote"),
    UPNP_DLNA("UPnP / DLNA")
}

data class DiscoveredPcReceiver(
    val id: String,
    val name: String,
    val host: String,
    val wsPort: Int = 8765,
    val protocol: CastProtocol = CastProtocol.CREED_CAST,
    val jellyfinSessionId: String? = null,
    val avTransportUrl: String? = null,
    val renderingControlUrl: String? = null,
    val avTransportServiceType: String = "urn:schemas-upnp-org:service:AVTransport:1",
    val renderingControlServiceType: String = "urn:schemas-upnp-org:service:RenderingControl:1"
)

object PcCastManager {
    private const val DISCOVERY_PORT = 7360
    private const val DISCOVERY_PROBE = "WHO_IS_CREED_MUSIC_PC"
    private const val SSDP_ADDRESS = "239.255.255.250"
    private const val SSDP_PORT = 1900

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .pingInterval(10, TimeUnit.SECONDS)
        .build()

    val discoveredDevices = mutableStateListOf<DiscoveredPcReceiver>()
    var isScanning by mutableStateOf(false)
        private set

    var connectedDevice by mutableStateOf<DiscoveredPcReceiver?>(null)
        private set

    val isConnected: Boolean
        get() = connectedDevice != null

    // Remote state reported back from the active receiver
    var remoteIsPlaying by mutableStateOf(false)
        private set
    var remotePositionMs by mutableLongStateOf(0L)
        private set
    var remoteDurationMs by mutableLongStateOf(0L)
        private set
    var remoteVolume by mutableFloatStateOf(1f)
        private set

    private var webSocket: WebSocket? = null
    private var syncJob: Job? = null
    private var lastLoadedTrackId: String? = null

    fun scanForPcReceivers() {
        if (isScanning) return
        isScanning = true
        scope.launch {
            val combined = withContext(Dispatchers.IO) {
                val creedDeferred = async { discoverCreedCastReceivers() }
                val jfDeferred = async { discoverJellyfinSessions() }
                val dlnaDeferred = async { discoverUpnpDlnaRenderers() }

                val all = LinkedHashMap<String, DiscoveredPcReceiver>()
                creedDeferred.await().forEach { all[it.id] = it }
                jfDeferred.await().forEach { all[it.id] = it }
                dlnaDeferred.await().forEach { all[it.id] = it }
                all.values.toList()
            }
            discoveredDevices.clear()
            discoveredDevices.addAll(combined)
            isScanning = false
        }
    }

    fun connect(device: DiscoveredPcReceiver) {
        disconnect(resumeLocal = false)
        lastLoadedTrackId = null
        val startPos = PlayerManager.currentPositionMs
        PlayerManager.exoPlayer?.pause()

        when (device.protocol) {
            CastProtocol.CREED_CAST -> connectCreedCast(device, startPos)
            CastProtocol.JELLYFIN_REMOTE -> connectJellyfinRemote(device, startPos)
            CastProtocol.UPNP_DLNA -> connectUpnpDlna(device, startPos)
        }
    }

    fun disconnect(resumeLocal: Boolean = true) {
        val prevDevice = connectedDevice
        val resumePos = remotePositionMs
        syncJob?.cancel()
        syncJob = null
        lastLoadedTrackId = null

        when (prevDevice?.protocol) {
            CastProtocol.CREED_CAST -> {
                runCatching { webSocket?.send(JSONObject().put("type", "DISCONNECT").toString()) }
                runCatching { webSocket?.close(1000, "User disconnected") }
            }
            CastProtocol.JELLYFIN_REMOTE -> {
                val sid = prevDevice.jellyfinSessionId
                if (!sid.isNullOrBlank()) {
                    scope.launch(Dispatchers.IO) {
                        sendJellyfinPlaystateCommand(sid, "Stop")
                    }
                }
            }
            CastProtocol.UPNP_DLNA -> {
                val avUrl = prevDevice.avTransportUrl
                val st = prevDevice.avTransportServiceType
                if (!avUrl.isNullOrBlank()) {
                    scope.launch(Dispatchers.IO) {
                        sendSoapAction(
                            controlUrl = avUrl,
                            serviceType = st,
                            action = "Stop",
                            innerXml = "<InstanceID>0</InstanceID>"
                        )
                    }
                }
            }
            null -> Unit
        }

        webSocket = null
        connectedDevice = null
        remoteIsPlaying = false

        if (resumeLocal && PlayerManager.durationMs > 0L) {
            PlayerManager.seekToFraction((resumePos.toFloat() / PlayerManager.durationMs).coerceIn(0f, 1f))
            if (!PlayerManager.isPlaying) PlayerManager.togglePlayPause()
        }
    }

    /** Sends the current track (and queue/lyrics where supported) to the active receiver. */
    fun sendFullState(
        startPositionMs: Long = PlayerManager.currentPositionMs,
        autoPlay: Boolean = true
    ) {
        val device = connectedDevice ?: return
        when (device.protocol) {
            CastProtocol.CREED_CAST -> sendCreedCastFullState(startPositionMs, autoPlay)
            CastProtocol.JELLYFIN_REMOTE -> sendJellyfinRemoteFullState(device, startPositionMs, autoPlay)
            CastProtocol.UPNP_DLNA -> sendUpnpDlnaFullState(device, startPositionMs, autoPlay)
        }
    }

    fun sendPlayPause() {
        val device = connectedDevice ?: return
        when (device.protocol) {
            CastProtocol.CREED_CAST -> {
                webSocket?.send(JSONObject().put("type", "TOGGLE_PLAY_PAUSE").toString())
            }
            CastProtocol.JELLYFIN_REMOTE -> {
                val sid = device.jellyfinSessionId ?: return
                val nextPlaying = !remoteIsPlaying
                remoteIsPlaying = nextPlaying
                PlayerManager.syncProgress()
                scope.launch(Dispatchers.IO) {
                    sendJellyfinPlaystateCommand(sid, if (nextPlaying) "Unpause" else "Pause")
                }
            }
            CastProtocol.UPNP_DLNA -> {
                val avUrl = device.avTransportUrl ?: return
                val st = device.avTransportServiceType
                val nextPlaying = !remoteIsPlaying
                remoteIsPlaying = nextPlaying
                PlayerManager.syncProgress()
                scope.launch(Dispatchers.IO) {
                    if (nextPlaying) {
                        sendSoapAction(
                            controlUrl = avUrl,
                            serviceType = st,
                            action = "Play",
                            innerXml = "<InstanceID>0</InstanceID><Speed>1</Speed>"
                        )
                    } else {
                        sendSoapAction(
                            controlUrl = avUrl,
                            serviceType = st,
                            action = "Pause",
                            innerXml = "<InstanceID>0</InstanceID>"
                        )
                    }
                }
            }
        }
    }

    fun sendSeek(positionMs: Long) {
        val device = connectedDevice ?: return
        remotePositionMs = positionMs
        when (device.protocol) {
            CastProtocol.CREED_CAST -> {
                webSocket?.send(JSONObject().put("type", "SEEK").put("positionMs", positionMs).toString())
            }
            CastProtocol.JELLYFIN_REMOTE -> {
                val sid = device.jellyfinSessionId ?: return
                val ticks = positionMs.coerceAtLeast(0L) * 10_000L
                scope.launch(Dispatchers.IO) {
                    sendJellyfinPlaystateCommand(sid, "Seek", mapOf("SeekPositionTicks" to ticks.toString()))
                }
            }
            CastProtocol.UPNP_DLNA -> {
                val avUrl = device.avTransportUrl ?: return
                val st = device.avTransportServiceType
                val targetTime = formatDlnaTime(positionMs)
                scope.launch(Dispatchers.IO) {
                    sendSoapAction(
                        controlUrl = avUrl,
                        serviceType = st,
                        action = "Seek",
                        innerXml = "<InstanceID>0</InstanceID><Unit>REL_TIME</Unit><Target>$targetTime</Target>"
                    )
                }
            }
        }
    }

    fun sendVolume(volume: Float) {
        val device = connectedDevice ?: return
        remoteVolume = volume.coerceIn(0f, 1f)
        val volInt = (remoteVolume * 100f).toInt().coerceIn(0, 100)
        when (device.protocol) {
            CastProtocol.CREED_CAST -> {
                webSocket?.send(JSONObject().put("type", "SET_VOLUME").put("volume", remoteVolume.toDouble()).toString())
            }
            CastProtocol.JELLYFIN_REMOTE -> {
                val sid = device.jellyfinSessionId ?: return
                scope.launch(Dispatchers.IO) {
                    sendJellyfinSetVolume(sessionId = sid, volumePercent = volInt)
                }
            }
            CastProtocol.UPNP_DLNA -> {
                val rcUrl = device.renderingControlUrl ?: return
                val st = device.renderingControlServiceType
                scope.launch(Dispatchers.IO) {
                    sendSoapAction(
                        controlUrl = rcUrl,
                        serviceType = st,
                        action = "SetVolume",
                        innerXml = "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredVolume>$volInt</DesiredVolume>"
                    )
                }
            }
        }
    }

    /* ───────────────────────────── 1. Creed Cast (UDP + WebSocket) ───────────────────────────── */

    private fun discoverCreedCastReceivers(): List<DiscoveredPcReceiver> {
        val map = LinkedHashMap<String, DiscoveredPcReceiver>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 450
                val probeBytes = DISCOVERY_PROBE.toByteArray(Charsets.UTF_8)
                val packet = DatagramPacket(
                    probeBytes,
                    probeBytes.size,
                    InetAddress.getByName("255.255.255.255"),
                    DISCOVERY_PORT
                )
                socket.send(packet)

                val deadline = System.currentTimeMillis() + 1400L
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val reply = DatagramPacket(buf, buf.size)
                        socket.receive(reply)
                        val json = JSONObject(String(reply.data, 0, reply.length, Charsets.UTF_8))
                        val id = "creed_" + json.optString("id", reply.address.hostAddress ?: "")
                        val name = json.optString("name", "Windows PC")
                        val port = json.optInt("wsPort", 8765)
                        val host = reply.address.hostAddress ?: continue
                        map[id] = DiscoveredPcReceiver(
                            id = id,
                            name = name,
                            host = host,
                            wsPort = port,
                            protocol = CastProtocol.CREED_CAST
                        )
                    } catch (_: SocketTimeoutException) {
                    }
                }
            }
        }
        return map.values.toList()
    }

    private fun connectCreedCast(device: DiscoveredPcReceiver, startPos: Long) {
        val req = Request.Builder()
            .url("ws://${device.host}:${device.wsPort}/cast")
            .build()

        webSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch {
                    connectedDevice = device
                    sendCreedCastFullState(startPositionMs = startPos, autoPlay = true)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch { handlePcMessage(text) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    if (connectedDevice?.id == device.id) {
                        connectedDevice = null
                        this@PcCastManager.webSocket = null
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scope.launch {
                    if (connectedDevice?.id == device.id) {
                        connectedDevice = null
                        this@PcCastManager.webSocket = null
                    }
                }
            }
        })
    }

    private fun sendCreedCastFullState(startPositionMs: Long, autoPlay: Boolean) {
        val ws = webSocket ?: return
        val track = PlayerManager.currentTrack ?: return
        scope.launch {
            val streamUrl = withContext(Dispatchers.IO) {
                if (track.isVideo) JellyfinManager.getMusicVideoStreamUrl(track.id)
                else JellyfinManager.getDirectStreamUrl(track.id)
            } ?: return@launch

            val animatedMp4Url = withContext(Dispatchers.IO) {
                if (!track.isVideo) AnimatedCoverManager.resolveMotionCoverUrl(track.imageUrl) else null
            }

            val rawLyrics = withContext(Dispatchers.IO) {
                JellyfinManager.getTrackLyrics(track.id)
            }

            val lyricsJson = JSONArray().apply {
                rawLyrics.forEach { line ->
                    put(JSONObject().apply {
                        put("startMs", line.startMs)
                        put("endMs", line.endMs)
                        put("text", line.text)
                        put("align", line.align.name)
                        put("isBackground", line.isBackground)
                        put("words", JSONArray().apply {
                            line.words.forEach { w ->
                                put(JSONObject().apply {
                                    put("startMs", w.startMs)
                                    put("endMs", w.endMs)
                                    put("text", w.text)
                                })
                            }
                        })
                    })
                }
            }

            val currentIdx = PlayerManager.currentIndex
            val queueJson = JSONArray().apply {
                PlayerManager.queue.drop(currentIdx + 1).take(30).forEach { q ->
                    put(JSONObject().apply {
                        put("id", q.id.toString())
                        put("title", q.title)
                        put("artist", formatArtistString(q.artist))
                        put("imageUrl", q.imageUrl ?: "")
                        put("isExplicit", q.isExplicit)
                    })
                }
            }

            val payload = JSONObject().apply {
                put("type", "LOAD_TRACK")
                put("senderName", "${Build.MANUFACTURER} ${Build.MODEL}")
                put("trackId", track.id.toString())
                put("title", track.title)
                put("artist", formatArtistString(track.artist))
                put("albumTitle", track.albumTitle)
                put("isExplicit", track.isExplicit)
                put("isVideo", track.isVideo)
                put("isLossless", track.isLossless)
                put("qualityLabel", track.losslessLabel ?: "")
                put("streamUrl", streamUrl)
                put("imageUrl", track.imageUrl ?: "")
                put("animatedCoverUrl", animatedMp4Url ?: "")
                put("positionMs", startPositionMs)
                put("autoPlay", autoPlay)
                put("shuffleOn", PlayerManager.isShuffleEnabled)
                put("repeatMode", PlayerManager.repeatMode.name)
                put("lyrics", lyricsJson)
                put("queue", queueJson)
            }
            ws.send(payload.toString())
        }
    }

    private fun handlePcMessage(raw: String) {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (obj.optString("type")) {
            "STATUS" -> {
                remoteIsPlaying = obj.optBoolean("isPlaying", false)
                remotePositionMs = obj.optLong("positionMs", 0L)
                remoteDurationMs = obj.optLong("durationMs", 0L)
                remoteVolume = obj.optDouble("volume", 1.0).toFloat()
                PlayerManager.syncProgress()
                if (obj.optBoolean("trackEnded", false)) {
                    PlayerManager.skipNext(fromAutoAdvance = true)
                }
            }
            "REQUEST_NEXT" -> {
                PlayerManager.skipNext()
                sendFullState(startPositionMs = 0L, autoPlay = true)
            }
            "REQUEST_PREV" -> {
                PlayerManager.skipPrevious()
                sendFullState(startPositionMs = 0L, autoPlay = true)
            }
            "PLAY_QUEUE_OFFSET" -> {
                val offset = obj.optInt("offset", 0)
                val targetIndex = PlayerManager.currentIndex + 1 + offset
                if (targetIndex in PlayerManager.queue.indices) {
                    PlayerManager.playTracks(PlayerManager.queue, targetIndex)
                    sendFullState(startPositionMs = 0L, autoPlay = true)
                }
            }
        }
    }

    /* ───────────────────────────── 2. Jellyfin Remote Control ───────────────────────────── */

    private fun discoverJellyfinSessions(): List<DiscoveredPcReceiver> {
        val (baseUrl, token, userId) = JellyfinManager.getRemoteSessionCredentials() ?: return emptyList()

        return runCatching {
            val req = Request.Builder()
                .url("$baseUrl/Sessions?ControllableByUserId=$userId")
                .addHeader("Authorization", jellyfinAuthHeader(token))
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                val arr = JSONArray(body)
                val out = mutableListOf<DiscoveredPcReceiver>()
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    if (!s.optBoolean("SupportsRemoteControl", false)) continue
                    val sessionId = s.optString("Id", "")
                    if (sessionId.isBlank()) continue
                    val deviceId = s.optString("DeviceId", "")
                    if (deviceId == "creed-music-android") continue
                    val deviceName = s.optString("DeviceName", "Jellyfin Client")
                    val clientName = s.optString("Client", "")
                    val displayName = if (clientName.isNotBlank() && !deviceName.contains(clientName, ignoreCase = true)) {
                        "$deviceName ($clientName)"
                    } else {
                        deviceName
                    }
                    val remoteEndpoint = s.optString("RemoteEndPoint", clientName.ifBlank { "Jellyfin Session" })
                    out += DiscoveredPcReceiver(
                        id = "jf_$sessionId",
                        name = displayName,
                        host = remoteEndpoint,
                        protocol = CastProtocol.JELLYFIN_REMOTE,
                        jellyfinSessionId = sessionId
                    )
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun connectJellyfinRemote(device: DiscoveredPcReceiver, startPos: Long) {
        connectedDevice = device
        remoteIsPlaying = true
        remotePositionMs = startPos
        remoteDurationMs = PlayerManager.durationMs
        sendJellyfinRemoteFullState(device, startPos, autoPlay = true)
        startJellyfinStatusPolling(device)
    }

    private fun sendJellyfinRemoteFullState(
        device: DiscoveredPcReceiver,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        val sid = device.jellyfinSessionId ?: return
        val (baseUrl, token, userId) = JellyfinManager.getRemoteSessionCredentials() ?: return
        val queue = PlayerManager.queue
        if (queue.isEmpty()) return
        val currentIdx = PlayerManager.currentIndex.coerceIn(0, queue.lastIndex)

        lastLoadedTrackId = PlayerManager.currentTrack?.id?.toString()
        scope.launch(Dispatchers.IO) {
            val startTicks = startPositionMs.coerceAtLeast(0L) * 10_000L
            val targetQueue = queue.drop(currentIdx).take(50)
            val itemIdsStr = targetQueue.joinToString(",") { it.id.toString() }

            val url = "$baseUrl/Sessions/$sid/Playing" +
                    "?ItemIds=$itemIdsStr" +
                    "&PlayCommand=PlayNow" +
                    "&StartIndex=0" +
                    "&StartPositionTicks=$startTicks" +
                    "&ControllingUserId=$userId"

            val auth = jellyfinAuthHeader(token)
            val req = Request.Builder()
                .url(url)
                .addHeader("X-Emby-Token", token)
                .addHeader("X-Emby-Authorization", auth)
                .addHeader("Authorization", auth)
                .post(ByteArray(0).toRequestBody(null, 0, 0))
                .build()

            runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string().orEmpty()
                        android.util.Log.e("PcCastManager", "JF Remote Playing HTTP ${resp.code} body=$errBody url=$url")
                    } else {
                        android.util.Log.e("PcCastManager", "JF Remote Playing OK HTTP ${resp.code} -> $sid")
                    }
                }
            }.onFailure { e ->
                android.util.Log.e("PcCastManager", "JF Remote Playing exception", e)
            }

            if (!autoPlay) {
                delay(250.milliseconds)
                sendJellyfinPlaystateCommand(sid, "Pause")
                remoteIsPlaying = false
            } else {
                remoteIsPlaying = true
            }
            withContext(Dispatchers.Main) {
                PlayerManager.syncProgress()
            }
        }
    }

    private fun startJellyfinStatusPolling(device: DiscoveredPcReceiver) {
        syncJob?.cancel()
        val sid = device.jellyfinSessionId ?: return
        syncJob = scope.launch {
            while (isActive && connectedDevice?.id == device.id) {
                delay(1200.milliseconds)
                val (baseUrl, token, _) = JellyfinManager.getRemoteSessionCredentials() ?: continue

                val status = withContext(Dispatchers.IO) {
                    runCatching {
                        val req = Request.Builder()
                            .url("$baseUrl/Sessions")
                            .addHeader("Authorization", jellyfinAuthHeader(token))
                            .get()
                            .build()
                        httpClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@runCatching null
                            val arr = JSONArray(resp.body?.string() ?: return@runCatching null)
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                if (obj.optString("Id") == sid) return@runCatching obj
                            }
                            null
                        }
                    }.getOrNull()
                } ?: continue

                val playState = status.optJSONObject("PlayState")
                val nowPlaying = status.optJSONObject("NowPlayingItem")
                if (playState != null) {
                    remoteIsPlaying = !playState.optBoolean("IsPaused", true)
                    remotePositionMs = playState.optLong("PositionTicks", 0L) / 10_000L
                    val vol = playState.optInt("VolumeLevel", -1)
                    if (vol in 0..100) remoteVolume = vol / 100f
                }
                if (nowPlaying != null) {
                    val runTicks = nowPlaying.optLong("RunTimeTicks", 0L)
                    if (runTicks > 0L) remoteDurationMs = runTicks / 10_000L
                    val playingId = nowPlaying.optString("Id", "")
                    if (playingId.isNotBlank() && lastLoadedTrackId != null && playingId != lastLoadedTrackId) {
                        val matchingIdx = PlayerManager.queue.indexOfFirst { it.id.toString() == playingId }
                        if (matchingIdx != -1 && matchingIdx != PlayerManager.currentIndex) {
                            lastLoadedTrackId = playingId
                            withContext(Dispatchers.Main) {
                                PlayerManager.playTracks(PlayerManager.queue, matchingIdx)
                            }
                        }
                    }
                }
                PlayerManager.syncProgress()
            }
        }
    }

    private fun sendJellyfinPlaystateCommand(
        sessionId: String,
        command: String,
        queryParams: Map<String, String> = emptyMap()
    ) {
        val (baseUrl, token, _) = JellyfinManager.getRemoteSessionCredentials() ?: return
        val qs = if (queryParams.isEmpty()) "" else "?" + queryParams.entries.joinToString("&") { "${it.key}=${it.value}" }
        val auth = jellyfinAuthHeader(token)
        val req = Request.Builder()
            .url("$baseUrl/Sessions/$sessionId/Playing/$command$qs")
            .addHeader("X-Emby-Token", token)
            .addHeader("X-Emby-Authorization", auth)
            .addHeader("Authorization", auth)
            .post("".toRequestBody("application/json".toMediaType()))
            .build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty()
                    android.util.Log.e("PcCastManager", "JF Remote Command $command HTTP ${resp.code}: $errBody")
                }
            }
        }
    }

    private fun sendJellyfinSetVolume(
        sessionId: String,
        volumePercent: Int
    ) {
        val (baseUrl, token, _) = JellyfinManager.getRemoteSessionCredentials() ?: return
        val auth = jellyfinAuthHeader(token)
        val body = JSONObject()
            .put("Name", "SetVolume")
            .put("Arguments", JSONObject().put("Volume", volumePercent.toString()))
            .toString()
            .toRequestBody("application/json".toMediaType())
        val req = Request.Builder()
            .url("$baseUrl/Sessions/$sessionId/Command")
            .addHeader("X-Emby-Token", token)
            .addHeader("X-Emby-Authorization", auth)
            .addHeader("Authorization", auth)
            .post(body)
            .build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val errBody = resp.body?.string().orEmpty()
                    android.util.Log.e("PcCastManager", "JF Remote SetVolume HTTP ${resp.code}: $errBody")
                }
            }
        }
    }

    private fun jellyfinAuthHeader(token: String): String {
        val deviceId = JellyfinManager.api?.deviceInfo?.id ?: "creed-music-${Build.MODEL.replace(" ", "-")}"
        return "MediaBrowser Client=\"Creed Music\", Device=\"${Build.MODEL}\", DeviceId=\"$deviceId\", Version=\"1.1.1\", Token=\"$token\""
    }

    /* ───────────────────────────── 3. UPnP / DLNA MediaRenderer ───────────────────────────── */

    private fun discoverUpnpDlnaRenderers(): List<DiscoveredPcReceiver> {
        val locations = LinkedHashSet<String>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 450
                val searchMsg = (
                        "M-SEARCH * HTTP/1.1\r\n" +
                                "HOST: $SSDP_ADDRESS:$SSDP_PORT\r\n" +
                                "MAN: \"ssdp:discover\"\r\n" +
                                "MX: 2\r\n" +
                                "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n"
                        ).toByteArray(Charsets.UTF_8)

                val packet = DatagramPacket(
                    searchMsg,
                    searchMsg.size,
                    InetAddress.getByName(SSDP_ADDRESS),
                    SSDP_PORT
                )
                socket.send(packet)

                val deadline = System.currentTimeMillis() + 1600L
                val buf = ByteArray(4096)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val reply = DatagramPacket(buf, buf.size)
                        socket.receive(reply)
                        val text = String(reply.data, 0, reply.length, Charsets.UTF_8)
                        val loc = text.lines()
                            .firstOrNull { it.startsWith("LOCATION:", ignoreCase = true) }
                            ?.substringAfter(":")
                            ?.trim()
                        if (!loc.isNullOrBlank()) locations.add(loc)
                    } catch (_: SocketTimeoutException) {
                    }
                }
            }
        }

        val renderers = mutableListOf<DiscoveredPcReceiver>()
        for (locationUrl in locations) {
            parseDlnaDeviceDescription(locationUrl)?.let { renderers.add(it) }
        }
        return renderers
    }

    private fun parseDlnaDeviceDescription(locationUrl: String): DiscoveredPcReceiver? {
        return runCatching {
            val req = Request.Builder().url(locationUrl).get().build()
            val xml = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string() ?: return null
            }
            val baseUri = URI(locationUrl)
            var friendlyName = baseUri.host ?: "DLNA Speaker"
            var udn = locationUrl
            var urlBase: String? = null
            var currentServiceType = ""
            var currentControlUrl = ""
            var avTransportUrl: String? = null
            var renderingControlUrl: String? = null
            var avTransportServiceType = "urn:schemas-upnp-org:service:AVTransport:1"
            var renderingControlServiceType = "urn:schemas-upnp-org:service:RenderingControl:1"

            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.substringAfterLast(':')) {
                        "friendlyName" -> friendlyName = parser.nextText().trim().ifBlank { friendlyName }
                        "UDN" -> udn = parser.nextText().trim().ifBlank { udn }
                        "URLBase" -> urlBase = parser.nextText().trim()
                        "serviceType" -> currentServiceType = parser.nextText().trim()
                        "controlURL" -> currentControlUrl = parser.nextText().trim()
                    }
                } else if (event == XmlPullParser.END_TAG && parser.name.substringAfterLast(':') == "service") {
                    if (currentControlUrl.isNotBlank()) {
                        val resolved = resolveUpnpControlUrl(urlBase ?: locationUrl, currentControlUrl)
                        when {
                            currentServiceType.contains("AVTransport", ignoreCase = true) -> {
                                avTransportUrl = resolved
                                if (currentServiceType.isNotBlank()) avTransportServiceType = currentServiceType
                            }
                            currentServiceType.contains("RenderingControl", ignoreCase = true) -> {
                                renderingControlUrl = resolved
                                if (currentServiceType.isNotBlank()) renderingControlServiceType = currentServiceType
                            }
                        }
                    }
                    currentServiceType = ""
                    currentControlUrl = ""
                }
                event = parser.next()
            }

            if (avTransportUrl == null) return null
            DiscoveredPcReceiver(
                id = "dlna_$udn",
                name = friendlyName,
                host = baseUri.host ?: "DLNA Renderer",
                protocol = CastProtocol.UPNP_DLNA,
                avTransportUrl = avTransportUrl,
                renderingControlUrl = renderingControlUrl,
                avTransportServiceType = avTransportServiceType,
                renderingControlServiceType = renderingControlServiceType
            )
        }.getOrNull()
    }

    private fun resolveUpnpControlUrl(baseUrl: String, controlUrl: String): String {
        if (controlUrl.startsWith("http://", true) || controlUrl.startsWith("https://", true)) {
            return controlUrl
        }
        return runCatching {
            URL(URL(baseUrl), controlUrl).toString()
        }.getOrDefault(controlUrl)
    }

    private fun connectUpnpDlna(device: DiscoveredPcReceiver, startPos: Long) {
        connectedDevice = device
        remoteIsPlaying = true
        remotePositionMs = startPos
        remoteDurationMs = PlayerManager.durationMs
        sendUpnpDlnaFullState(device, startPos, autoPlay = true)
        startUpnpDlnaStatusPolling(device)
    }

    private fun sendUpnpDlnaFullState(
        device: DiscoveredPcReceiver,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        val avUrl = device.avTransportUrl ?: return
        val st = device.avTransportServiceType
        val track = PlayerManager.currentTrack ?: return
        lastLoadedTrackId = track.id.toString()

        scope.launch(Dispatchers.IO) {
            val streamUrl = if (track.isVideo) {
                JellyfinManager.getMusicVideoStreamUrl(track.id)
            } else {
                val creds = JellyfinManager.getRemoteSessionCredentials()
                if (creds != null) {
                    val (baseUrl, token, uid) = creds
                    "$baseUrl/Audio/${track.id}/stream.mp3?UserId=$uid&DeviceId=creed-dlna&AudioCodec=mp3&MaxStreamingBitrate=320000&api_key=$token"
                } else {
                    JellyfinManager.getDirectStreamUrl(track.id)
                }
            } ?: return@launch

            val escapedUri = escapeXml(streamUrl)
            val didl = escapeXml(
                buildDidlLiteMetadata(
                    track = track,
                    streamUrl = streamUrl,
                    durationMs = PlayerManager.durationMs
                )
            )

            sendSoapAction(
                controlUrl = avUrl,
                serviceType = st,
                action = "Stop",
                innerXml = "<InstanceID>0</InstanceID>"
            )
            delay(150.milliseconds)

            var setUriResp = sendSoapAction(
                controlUrl = avUrl,
                serviceType = st,
                action = "SetAVTransportURI",
                innerXml = "<InstanceID>0</InstanceID><CurrentURI>$escapedUri</CurrentURI><CurrentURIMetaData>$didl</CurrentURIMetaData>"
            )
            // Fallback if renderer rejects DIDL-Lite metadata: retry SetAVTransportURI with empty metadata
            if (setUriResp == null || setUriResp.contains("Fault", ignoreCase = true) || setUriResp.contains("Error", ignoreCase = true)) {
                android.util.Log.w("PcCastManager", "SetAVTransportURI with DIDL metadata failed for $avUrl, retrying with empty metadata")
                setUriResp = sendSoapAction(
                    controlUrl = avUrl,
                    serviceType = st,
                    action = "SetAVTransportURI",
                    innerXml = "<InstanceID>0</InstanceID><CurrentURI>$escapedUri</CurrentURI><CurrentURIMetaData></CurrentURIMetaData>"
                )
            }

            // Abort Play/Seek if SetAVTransportURI completely failed to prevent UPnP Error 701 (Transition not available)
            if (setUriResp == null || setUriResp.contains("Fault", ignoreCase = true) || setUriResp.contains("Error", ignoreCase = true)) {
                android.util.Log.e("PcCastManager", "SetAVTransportURI failed completely for $avUrl")
                return@launch
            }

            delay(250.milliseconds)

            if (autoPlay) {
                sendSoapAction(
                    controlUrl = avUrl,
                    serviceType = st,
                    action = "Play",
                    innerXml = "<InstanceID>0</InstanceID><Speed>1</Speed>"
                )
                remoteIsPlaying = true
                withContext(Dispatchers.Main) {
                    PlayerManager.syncProgress()
                }
            }

            if (startPositionMs > 1000L) {
                delay(350.milliseconds)
                sendSoapAction(
                    controlUrl = avUrl,
                    serviceType = st,
                    action = "Seek",
                    innerXml = "<InstanceID>0</InstanceID><Unit>REL_TIME</Unit><Target>${formatDlnaTime(startPositionMs)}</Target>"
                )
            }
        }
    }

    private fun startUpnpDlnaStatusPolling(device: DiscoveredPcReceiver) {
        syncJob?.cancel()
        val avUrl = device.avTransportUrl ?: return
        val st = device.avTransportServiceType
        syncJob = scope.launch {
            var sawPlaying = false
            while (isActive && connectedDevice?.id == device.id) {
                delay(1200.milliseconds)
                val posResp = withContext(Dispatchers.IO) {
                    sendSoapAction(
                        controlUrl = avUrl,
                        serviceType = st,
                        action = "GetPositionInfo",
                        innerXml = "<InstanceID>0</InstanceID>"
                    )
                }
                val transportResp = withContext(Dispatchers.IO) {
                    sendSoapAction(
                        controlUrl = avUrl,
                        serviceType = st,
                        action = "GetTransportInfo",
                        innerXml = "<InstanceID>0</InstanceID>"
                    )
                }

                if (posResp != null) {
                    val relTime = extractXmlTagValue(posResp, "RelTime")
                    val trackDur = extractXmlTagValue(posResp, "TrackDuration")
                    parseDlnaTimeMs(relTime)?.let { remotePositionMs = it }
                    parseDlnaTimeMs(trackDur)?.takeIf { it > 0L }?.let { remoteDurationMs = it }
                }

                val state = transportResp?.let { extractXmlTagValue(it, "CurrentTransportState") } ?: ""
                if (state.equals("PLAYING", ignoreCase = true)) {
                    remoteIsPlaying = true
                    sawPlaying = true
                } else if (state.equals("PAUSED_PLAYBACK", ignoreCase = true)) {
                    remoteIsPlaying = false
                } else if (state.equals("STOPPED", ignoreCase = true) && sawPlaying) {
                    sawPlaying = false
                    remoteIsPlaying = false
                    PlayerManager.skipNext(fromAutoAdvance = true)
                    sendUpnpDlnaFullState(device, 0L, autoPlay = true)
                }
                PlayerManager.syncProgress()
            }
        }
    }

    private fun sendSoapAction(
        controlUrl: String,
        serviceType: String,
        action: String,
        innerXml: String
    ): String? {
        val envelope = """
            <?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
              <s:Body>
                <u:$action xmlns:u="$serviceType">$innerXml</u:$action>
              </s:Body>
            </s:Envelope>
        """.trimIndent()

        return runCatching {
            val req = Request.Builder()
                .url(controlUrl)
                .addHeader("SOAPACTION", "\"$serviceType#$action\"")
                .post(envelope.toRequestBody("text/xml; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string()
                if (!resp.isSuccessful) {
                    android.util.Log.e("PcCastManager", "SOAP $action HTTP ${resp.code}: $text")
                    null
                } else {
                    text
                }
            }
        }.getOrNull()
    }

    private fun buildDidlLiteMetadata(
        track: PlayingTrack,
        streamUrl: String,
        durationMs: Long
    ): String {
        val upnpClass = if (track.isVideo) "object.item.videoItem" else "object.item.audioItem.musicTrack"
        val protocolInfo = if (track.isVideo) "http-get:*:video/mp4:*" else "http-get:*:audio/mpeg:*"
        val durAttr = if (durationMs > 0L) " duration=\"${formatDlnaTime(durationMs)}\"" else ""
        val artTag = track.imageUrl?.takeIf { it.isNotBlank() }?.let {
            "<upnp:albumArtURI>${escapeXml(it)}</upnp:albumArtURI>"
        } ?: ""
        return """
            <DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">
              <item id="${escapeXml(track.id.toString())}" parentID="0" restricted="1">
                <dc:title>${escapeXml(track.title)}</dc:title>
                <dc:creator>${escapeXml(formatArtistString(track.artist))}</dc:creator>
                <upnp:artist>${escapeXml(formatArtistString(track.artist))}</upnp:artist>
                <upnp:album>${escapeXml(track.albumTitle)}</upnp:album>
                $artTag
                <upnp:class>$upnpClass</upnp:class>
                <res protocolInfo="$protocolInfo"$durAttr>${escapeXml(streamUrl)}</res>
              </item>
            </DIDL-Lite>
        """.trimIndent()
    }

    private fun formatDlnaTime(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L)) / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    private fun parseDlnaTimeMs(raw: String?): Long? {
        if (raw.isNullOrBlank() || raw.equals("NOT_IMPLEMENTED", ignoreCase = true)) return null
        val parts = raw.substringBefore('.').split(':')
        if (parts.size != 3) return null
        val h = parts[0].toLongOrNull() ?: return null
        val m = parts[1].toLongOrNull() ?: return null
        val s = parts[2].toLongOrNull() ?: return null
        return ((h * 3600L) + (m * 60L) + s) * 1000L
    }

    private fun extractXmlTagValue(xml: String, tagName: String): String? {
        val regex = Regex("<(?:[a-zA-Z0-9_]+:)?$tagName[^>]*>([^<]*)</(?:[a-zA-Z0-9_]+:)?$tagName>")
        return regex.find(xml)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
