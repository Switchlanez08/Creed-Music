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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

data class DiscoveredPcReceiver(
    val id: String,
    val name: String,
    val host: String,
    val wsPort: Int
)

object PcCastManager {
    private const val DISCOVERY_PORT = 7360
    private const val DISCOVERY_PROBE = "WHO_IS_CREED_MUSIC_PC"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val httpClient = OkHttpClient.Builder()
        .pingInterval(10, TimeUnit.SECONDS)
        .build()

    val discoveredDevices = mutableStateListOf<DiscoveredPcReceiver>()
    var isScanning by mutableStateOf(false)
        private set

    var connectedDevice by mutableStateOf<DiscoveredPcReceiver?>(null)
        private set

    val isConnected: Boolean
        get() = connectedDevice != null

    // Remote state reported back from the Windows PC app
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

    fun scanForPcReceivers() {
        if (isScanning) return
        isScanning = true
        scope.launch {
            val found = withContext(Dispatchers.IO) {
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

                        val deadline = System.currentTimeMillis() + 1800L
                        val buf = ByteArray(2048)
                        while (System.currentTimeMillis() < deadline) {
                            try {
                                val reply = DatagramPacket(buf, buf.size)
                                socket.receive(reply)
                                val json = JSONObject(String(reply.data, 0, reply.length, Charsets.UTF_8))
                                val id = json.optString("id", reply.address.hostAddress ?: "")
                                val name = json.optString("name", "Windows PC")
                                val port = json.optInt("wsPort", 8765)
                                val host = reply.address.hostAddress ?: continue
                                map[id] = DiscoveredPcReceiver(id, name, host, port)
                            } catch (_: SocketTimeoutException) {
                            }
                        }
                    }
                }
                map.values.toList()
            }
            discoveredDevices.clear()
            discoveredDevices.addAll(found)
            isScanning = false
        }
    }

    fun connect(device: DiscoveredPcReceiver) {
        disconnect(resumeLocal = false)
        val req = Request.Builder()
            .url("ws://${device.host}:${device.wsPort}/cast")
            .build()

        webSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch {
                    connectedDevice = device
                    // Pause local phone playback when handing off to PC
                    val startPos = PlayerManager.currentPositionMs
                    if (PlayerManager.isPlaying) {
                        PlayerManager.togglePlayPause()
                    }
                    sendFullState(startPositionMs = startPos, autoPlay = true)
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch {
                    handlePcMessage(text)
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    connectedDevice = null
                    this@PcCastManager.webSocket = null
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scope.launch {
                    connectedDevice = null
                    this@PcCastManager.webSocket = null
                }
            }
        })
    }

    fun disconnect(resumeLocal: Boolean = true) {
        val resumePos = remotePositionMs
        runCatching { webSocket?.send(JSONObject().put("type", "DISCONNECT").toString()) }
        runCatching { webSocket?.close(1000, "User disconnected") }
        webSocket = null
        connectedDevice = null
        syncJob?.cancel()
        if (resumeLocal && PlayerManager.durationMs > 0L) {
            PlayerManager.seekToFraction((resumePos.toFloat() / PlayerManager.durationMs).coerceIn(0f, 1f))
            if (!PlayerManager.isPlaying) PlayerManager.togglePlayPause()
        }
    }

    /** Sends the current track, stream URL, animated MP4 cover URL, TTML lyrics, and Up Next queue to the PC. */
    fun sendFullState(
        startPositionMs: Long = PlayerManager.currentPositionMs,
        autoPlay: Boolean = true
    ) {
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

    fun sendPlayPause() {
        webSocket?.send(JSONObject().put("type", "TOGGLE_PLAY_PAUSE").toString())
    }

    fun sendSeek(positionMs: Long) {
        remotePositionMs = positionMs
        webSocket?.send(JSONObject().put("type", "SEEK").put("positionMs", positionMs).toString())
    }
    fun sendVolume(volume: Float) {
        remoteVolume = volume.coerceIn(0f, 1f)
        webSocket?.send(JSONObject().put("type", "SET_VOLUME").put("volume", remoteVolume.toDouble()).toString())
    }
    private fun handlePcMessage(raw: String) {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return
        when (obj.optString("type")) {
            "STATUS" -> {
                val wasPlaying = remoteIsPlaying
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
}
