package com.switchlanez08.lunarmusic

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.annotation.OptIn
import com.switchlanez08.lunarmusic.ui.screens.nowplaying.NowPlayingHistory
import com.switchlanez08.lunarmusic.ui.screens.nowplaying.NowPlayingListItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

@OptIn(UnstableApi::class)
object PlayerManager {
    private var appContext: Context? = null
    private var audioCache: SimpleCache? = null
    private var activeCacheLimitMb: Int = -1
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var exoPlayer: ExoPlayer? = null
        private set

    private var sessionController: MediaController? = null

    // Secondary player used for overlapping audio crossfades
    private var incomingPlayer: ExoPlayer? = null
    private var isCrossfading = false
    private var crossfadeTargetIndex = -1
    private var crossfadeFromAutoplay = false
    private var monitorJob: Job? = null

    // Sound Check (ReplayGain / LUFS volume normalization)
    @Volatile
    private var processorTargetGain: Float = 1.0f
    private var currentSoundCheckGain: Float = 1.0f
    private var incomingSoundCheckGain: Float = 1.0f
    private var activePlaySessionId: String = UUID.randomUUID().toString()
    private var reportedTrackId: UUID? = null
    private var progressReportJob: Job? = null

    private fun startProgressReporter() {
        if (progressReportJob?.isActive == true) return
        progressReportJob = scope.launch {
            while (isActive) {
                delay(10_000L)
                val p = exoPlayer ?: break
                val t = currentTrack ?: break
                if (reportedTrackId != t.id || !p.isPlaying) break
                JellyfinManager.reportPlaybackProgress(
                    itemId = t.id,
                    playSessionId = activePlaySessionId,
                    positionMs = p.currentPosition.coerceAtLeast(0L),
                    isPaused = false,
                    eventName = "timeupdate"
                )
            }
        }
    }

    private fun stopProgressReporter() {
        progressReportJob?.cancel()
        progressReportJob = null
    }

    private fun notifyTrackStarted(
        track: PlayingTrack,
        positionMs: Long = 0L,
        completedPrevious: Boolean = false,
        previousPositionMs: Long? = null
    ) {
        val prevId = reportedTrackId
        val prevSession = activePlaySessionId
        val livePos = exoPlayer?.currentPosition?.takeIf { it > 0L } ?: currentPositionMs
        val prevPos = previousPositionMs
            ?: if (completedPrevious && durationMs > 0L) durationMs
            else if (completedPrevious) (exoPlayer?.duration?.takeIf { it > 0L } ?: livePos)
            else livePos

        if (prevId != null && prevId != track.id) {
            val prevDur = durationMs.takeIf { it > 0L } ?: 0L
            val countedAsPlay = completedPrevious || (prevDur > 0L && prevPos >= (prevDur * 0.90).toLong())
            scope.launch {
                if (countedAsPlay) {
                    SmartPlaylistEvaluator.recordTrackPlayed(prevId)
                }
                JellyfinManager.reportPlaybackStopped(prevId, prevSession, prevPos, countedAsPlay = countedAsPlay)
            }
        }

        val newSession = UUID.randomUUID().toString()
        activePlaySessionId = newSession
        reportedTrackId = track.id
        scope.launch {
            JellyfinManager.reportPlaybackStart(
                itemId = track.id,
                playSessionId = newSession,
                positionMs = positionMs,
                isPaused = false
            )
        }
    }

    private fun notifyTrackStopped(finalPositionMs: Long = currentPositionMs) {
        val prevId = reportedTrackId ?: return
        val prevSession = activePlaySessionId
        val prevDur = durationMs.takeIf { it > 0L } ?: 0L
        val countedAsPlay = prevDur > 0L && finalPositionMs >= (prevDur * 0.90).toLong()
        reportedTrackId = null
        stopProgressReporter()
        scope.launch {
            if (countedAsPlay) {
                SmartPlaylistEvaluator.recordTrackPlayed(prevId)
            }
            JellyfinManager.reportPlaybackStopped(prevId, prevSession, finalPositionMs, countedAsPlay = countedAsPlay)
        }
    }

    private fun effectiveGain(rawGain: Float): Float {
        return if (AppSettingsManager.soundCheckEnabled) rawGain else 1.0f
    }

    fun applySoundCheckSetting() {
        processorTargetGain = effectiveGain(currentSoundCheckGain)
        if (!isCrossfading) {
            exoPlayer?.volume = processorTargetGain
        }
    }

    private fun fetchAndApplySoundCheck(trackId: UUID, isIncoming: Boolean) {
        val cached = JellyfinManager.getCachedNormalizationMultiplier(trackId)
        if (cached != null) {
            if (isIncoming) {
                if (isCrossfading) incomingSoundCheckGain = cached
            } else if (currentTrack?.id == trackId) {
                currentSoundCheckGain = cached
                processorTargetGain = effectiveGain(cached)
                if (!isCrossfading) exoPlayer?.volume = processorTargetGain
            }
            return
        }

        scope.launch {
            val gain = JellyfinManager.getTrackNormalizationMultiplier(trackId)
            if (isIncoming) {
                if (isCrossfading) {
                    incomingSoundCheckGain = gain
                }
            } else if (currentTrack?.id == trackId) {
                currentSoundCheckGain = gain
                processorTargetGain = effectiveGain(gain)
                if (!isCrossfading) {
                    exoPlayer?.volume = processorTargetGain
                }
            }
        }
    }

    var currentTrack by mutableStateOf<PlayingTrack?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isOffline by mutableStateOf(false)
        private set
    var currentPositionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var queue by mutableStateOf<List<PlayingTrack>>(emptyList())
        private set
    var currentIndex by mutableIntStateOf(0)
        private set

    var isShuffleEnabled by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(RepeatMode.OFF)
        private set
    var isAutoplayEnabled by mutableStateOf(true)
        private set
    var autoplayQueue by mutableStateOf<List<PlayingTrack>>(emptyList())
        private set

    private var autoplayFetchJob: Job? = null
    private var lastAutoplaySeedId: UUID? = null

    private fun syncExoRepeatMode() {
        val player = exoPlayer ?: return
        val hasAnyCrossfade = AppSettingsManager.crossfadeMode != CrossfadeMode.OFF
        player.repeatMode = when {
            repeatMode == RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            repeatMode == RepeatMode.ALL && !hasAnyCrossfade -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun toggleShuffle() {
        isShuffleEnabled = !isShuffleEnabled
        if (isShuffleEnabled && queue.size > 1) {
            val current = queue.getOrNull(currentIndex)
            val rest = queue.filterIndexed { idx, _ -> idx != currentIndex }.shuffled()
            if (current != null) {
                queue = listOf(current) + rest
                currentIndex = 0
                syncFullQueueToExoPlayer(keepCurrentPlayback = true)
            }
        }
        savePlaybackSession(force = true)
        PlaybackService.refreshCustomLayout()
    }

    fun cycleRepeatMode() {
        repeatMode = when (repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        if (repeatMode == RepeatMode.ONE && isCrossfading) {
            cancelActiveCrossfade()
        }
        syncExoRepeatMode()
        savePlaybackSession(force = true)
        PlaybackService.refreshCustomLayout()
    }

    fun toggleAutoplay() {
        isAutoplayEnabled = !isAutoplayEnabled
        if (isAutoplayEnabled) {
            val seed = queue.lastOrNull()?.id ?: currentTrack?.id
            if (seed != null) refreshAutoplayQueue(seed, force = true)
        } else {
            autoplayFetchJob?.cancel()
            autoplayQueue = emptyList()
            lastAutoplaySeedId = null
        }
        savePlaybackSession(force = true)
        PlaybackService.refreshCustomLayout()
    }

    private fun refreshAutoplayQueue(seedId: UUID, force: Boolean = false) {
        if (!isAutoplayEnabled) return
        if (!force && lastAutoplaySeedId == seedId && autoplayQueue.isNotEmpty()) return
        lastAutoplaySeedId = seedId
        autoplayFetchJob?.cancel()
        autoplayFetchJob = scope.launch {
            val existingIds = queue.map { it.id }.toSet()
            val tracks = JellyfinManager.getInstantMixTracks(seedId)
                .filterNot { it.id in existingIds }
            if (isAutoplayEnabled && lastAutoplaySeedId == seedId) {
                autoplayQueue = tracks
            }
        }
    }

    fun playFromAutoplay(index: Int) {
        if (index !in autoplayQueue.indices) return
        val picked = autoplayQueue[index]
        val remainingAutoplay = autoplayQueue.drop(index + 1)
        autoplayQueue = remainingAutoplay
        lastAutoplaySeedId = picked.id
        val updatedQueue = queue + picked
        playTracks(updatedQueue, updatedQueue.lastIndex)
        if (remainingAutoplay.size < 5) {
            refreshAutoplayQueue(picked.id, force = true)
        }
    }

    fun toggleCurrentTrackFavorite() {
        val track = currentTrack ?: return
        scope.launch {
            JellyfinManager.toggleTrackFavorite(track.id)
            PlaybackService.refreshCustomLayout()
        }
    }

    private const val SESSION_PREFS_NAME = "playback_session_prefs"
    private const val KEY_SESSION_JSON = "saved_playback_session_v1"
    private var lastSessionSaveElapsedMs: Long = 0L

    private fun savePlaybackSession(force: Boolean = false) {
        val ctx = appContext ?: return
        val now = android.os.SystemClock.elapsedRealtime()
        if (!force && now - lastSessionSaveElapsedMs < 4_000L) return
        lastSessionSaveElapsedMs = now

        val active = currentTrack
        if (queue.isEmpty() || active == null || active.albumTitle.equals("Radio", ignoreCase = true)) {
            if (queue.isEmpty()) {
                ctx.getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().remove(KEY_SESSION_JSON).apply()
            }
            return
        }

        val livePos = exoPlayer?.currentPosition?.takeIf { it > 0L } ?: currentPositionMs
        runCatching {
            val arr = org.json.JSONArray()
            queue.forEach { t ->
                arr.put(
                    org.json.JSONObject().apply {
                        put("id", t.id.toString())
                        put("title", t.title)
                        put("artist", t.artist)
                        put("albumTitle", t.albumTitle ?: "")
                        put("imageUrl", t.imageUrl ?: "")
                        put("isLossless", t.isLossless)
                        put("losslessLabel", t.losslessLabel ?: "")
                        put("audioDetails", t.audioDetails ?: "")
                        put("isExplicit", t.isExplicit)
                        put("isVideo", t.isVideo)
                    }
                )
            }
            val root = org.json.JSONObject().apply {
                put("currentIndex", currentIndex.coerceIn(0, queue.lastIndex))
                put("positionMs", livePos.coerceAtLeast(0L))
                put("durationMs", durationMs.coerceAtLeast(0L))
                put("shuffle", isShuffleEnabled)
                put("repeatMode", repeatMode.name)
                put("autoplay", isAutoplayEnabled)
                put("queue", arr)
            }
            ctx.getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SESSION_JSON, root.toString())
                .apply()
        }
    }

    private fun restorePlaybackSession(appCtx: Context) {
        if (currentTrack != null || queue.isNotEmpty()) return
        val raw = appCtx.getSharedPreferences(SESSION_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SESSION_JSON, null) ?: return

        runCatching {
            val root = org.json.JSONObject(raw)
            val arr = root.optJSONArray("queue") ?: return
            if (arr.length() == 0) return

            val restoredQueue = mutableListOf<PlayingTrack>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = runCatching { UUID.fromString(obj.getString("id")) }.getOrNull() ?: continue
                restoredQueue.add(
                    PlayingTrack(
                        id = id,
                        title = obj.optString("title", "Unknown"),
                        artist = obj.optString("artist", "Unknown Artist"),
                        albumTitle = obj.optString("albumTitle", ""),
                        imageUrl = obj.optString("imageUrl").takeIf { it.isNotEmpty() },
                        isLossless = obj.optBoolean("isLossless", false),
                        losslessLabel = obj.optString("losslessLabel").takeIf { it.isNotEmpty() },
                        audioDetails = obj.optString("audioDetails").takeIf { it.isNotEmpty() },
                        isExplicit = obj.optBoolean("isExplicit", false),
                        isVideo = obj.optBoolean("isVideo", false)
                    )
                )
            }
            if (restoredQueue.isEmpty()) return

            val savedIdx = root.optInt("currentIndex", 0).coerceIn(0, restoredQueue.lastIndex)
            val savedPos = root.optLong("positionMs", 0L).coerceAtLeast(0L)
            val savedDur = root.optLong("durationMs", 0L).coerceAtLeast(0L)
            val savedShuffle = root.optBoolean("shuffle", false)
            val savedAutoplay = root.optBoolean("autoplay", true)
            val savedRepeat = runCatching {
                RepeatMode.valueOf(root.optString("repeatMode", RepeatMode.OFF.name))
            }.getOrDefault(RepeatMode.OFF)

            val track = restoredQueue[savedIdx]
            queue = restoredQueue
            currentIndex = savedIdx
            currentTrack = track
            currentPositionMs = savedPos
            durationMs = savedDur
            isShuffleEnabled = savedShuffle
            isAutoplayEnabled = savedAutoplay
            repeatMode = savedRepeat
            isPlaying = false

            val player = exoPlayer ?: return
            val mediaUri = resolveTrackUri(track) ?: return
            player.stop()
            player.clearMediaItems()
            if (shouldUseFullQueueGapless(restoredQueue)) {
                val items = restoredQueue.mapNotNull { t ->
                    resolveTrackUri(t)?.let { uri -> buildMediaItem(t, uri) }
                }
                if (items.size == restoredQueue.size) {
                    player.setMediaItems(items, savedIdx, savedPos)
                } else {
                    player.setMediaItem(buildMediaItem(track, mediaUri), savedPos)
                }
            } else {
                player.setMediaItem(buildMediaItem(track, mediaUri), savedPos)
            }
            syncExoRepeatMode()
            player.playWhenReady = false
            player.prepare()
            updateLockScreenArtwork(track)
            PlaybackService.refreshCustomLayout()

            if (isAutoplayEnabled) {
                val seedId = restoredQueue.lastOrNull()?.id ?: track.id
                refreshAutoplayQueue(seedId)
            }
        }
    }

    fun init(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        NowPlayingHistory.init(appCtx)
        AppSettingsManager.init(appCtx)
        com.switchlanez08.lunarmusic.playback.equalizer.AutoEqManager.init(appCtx)

        registerNetworkObserver(appCtx)
        val desiredMb = AppSettingsManager.playbackCacheMb
        if (exoPlayer == null || activeCacheLimitMb != desiredMb) {
            buildOrRebuildPlayer(appCtx, desiredMb)
        }
        restorePlaybackSession(appCtx)
        startCrossfadeMonitor()
        startProgressReporter()
        connectMediaController(appCtx)
    }

    private fun connectMediaController(appCtx: Context) {
        if (sessionController != null) return
        runCatching {
            val token = SessionToken(appCtx, ComponentName(appCtx, PlaybackService::class.java))
            val future = MediaController.Builder(appCtx, token).buildAsync()
            future.addListener(
                {
                    runCatching { sessionController = future.get() }
                },
                ContextCompat.getMainExecutor(appCtx)
            )
        }
    }

    fun reconfigurePlaybackCache(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        val desiredMb = AppSettingsManager.playbackCacheMb
        if (activeCacheLimitMb == desiredMb && exoPlayer != null) return

        val wasPlaying = isPlaying
        val savedQueue = queue
        val savedIndex = currentIndex
        val savedPositionMs = currentPositionMs

        buildOrRebuildPlayer(appCtx, desiredMb)

        if (savedQueue.isNotEmpty() && savedIndex in savedQueue.indices) {
            val track = savedQueue[savedIndex]
            val mediaUri = resolveTrackUri(track)
            if (mediaUri != null) {
                exoPlayer?.apply {
                    setMediaItem(buildMediaItem(track, mediaUri))
                    prepare()
                    if (savedPositionMs > 0L) seekTo(savedPositionMs)
                    playWhenReady = wasPlaying
                }
                updateLockScreenArtwork(track)
            }
        }
    }

    private fun createCacheOrHttpMediaSourceFactory(appCtx: Context, cacheLimitMb: Int): DefaultMediaSourceFactory {
        val authHeaders = buildMap {
            JellyfinManager.api?.accessToken?.let { token ->
                val deviceName = android.os.Build.MODEL
                val deviceId = "lunar-music-${deviceName.replace(" ", "-")}"
                val mbAuth = """MediaBrowser Client="Lunar Music", Device="$deviceName", DeviceId="$deviceId", Version="1.0.0", Token="$token""""
                put("X-Emby-Token", token)
                put("X-Emby-Authorization", mbAuth)
                put("Authorization", mbAuth)
            }
        }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setDefaultRequestProperties(authHeaders + ("Icy-MetaData" to "1"))

        val upstreamFactory = DefaultDataSource.Factory(appCtx, httpFactory)

        return if (cacheLimitMb > 0) {
            val cacheDir = File(appCtx.cacheDir, "playback_audio_cache")
            val maxBytes = cacheLimitMb.toLong() * 1024L * 1024L
            val cache = audioCache ?: runCatching {
                SimpleCache(
                    cacheDir,
                    LeastRecentlyUsedCacheEvictor(maxBytes),
                    StandaloneDatabaseProvider(appCtx)
                ).also { audioCache = it }
            }.getOrNull()

            if (cache != null) {
                val cacheDataSourceFactory = CacheDataSource.Factory()
                    .setCache(cache)
                    .setUpstreamDataSourceFactory(upstreamFactory)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

                val uncachedHttpFactory = DefaultDataSource.Factory(
                    appCtx,
                    DefaultHttpDataSource.Factory()
                        .setAllowCrossProtocolRedirects(true)
                        .setConnectTimeoutMs(15_000)
                        .setReadTimeoutMs(15_000)
                        .setDefaultRequestProperties(mapOf("Icy-MetaData" to "1"))
                )


                val routingFactory = androidx.media3.datasource.DataSource.Factory {
                    if (currentTrack?.albumTitle.equals("Radio", ignoreCase = true)) {
                        uncachedHttpFactory.createDataSource()
                    } else {
                        cacheDataSourceFactory.createDataSource()
                    }
                }

                DefaultMediaSourceFactory(routingFactory)
            } else {
                DefaultMediaSourceFactory(upstreamFactory)
            }
        } else {
            DefaultMediaSourceFactory(upstreamFactory)
        }
    }
    private fun buildSingleExoPlayer(appCtx: Context, cacheLimitMb: Int, attachMainListeners: Boolean): ExoPlayer {
        val mediaSourceFactory = createCacheOrHttpMediaSourceFactory(appCtx, cacheLimitMb)
        val renderersFactory = object : DefaultRenderersFactory(appCtx) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): androidx.media3.exoplayer.audio.AudioSink {
                return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessorChain(
                        androidx.media3.exoplayer.audio.DefaultAudioSink.DefaultAudioProcessorChain(
                            com.switchlanez08.lunarmusic.playback.equalizer.ParametricEqAudioProcessor()
                        )
                    )
                    .build()
            }
        }.apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,
                45_000,
                1_500,
                3_000
            )
            .setBackBuffer(
                30_000,
                true
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        return ExoPlayer.Builder(appCtx, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, attachMainListeners)
            .setLoadControl(loadControl)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setHandleAudioBecomingNoisy(attachMainListeners)
            .build().apply {
                if (attachMainListeners) {
                    attachPrimaryListeners(this)
                }
            }
    }
    private var activeRadioStationName: String? = null

    private val primaryPlayerListener = object : Player.Listener {
        private fun applyLiveRadioTitle(rawTitle: String) {
            val track = currentTrack ?: return
            if (!track.albumTitle.equals("Radio", ignoreCase = true)) return

            val clean = rawTitle.trim()
            if (clean.isEmpty()) return

            val stationName = activeRadioStationName ?: track.title
            if (clean.equals(stationName, ignoreCase = true)) return

            val parts = clean.split(" - ", limit = 2)
            val parsedArtist = if (parts.size == 2) parts[0].trim() else stationName
            val parsedSong = if (parts.size == 2) parts[1].trim() else clean

            if (parsedSong.isNotEmpty() && (parsedSong != track.title || parsedArtist != track.artist)) {
                currentTrack = track.copy(
                    title = parsedSong,
                    artist = parsedArtist
                )
                PlaybackService.refreshCustomLayout()
            }
        }

        override fun onMetadata(metadata: androidx.media3.common.Metadata) {
            for (i in 0 until metadata.length()) {
                val entry = metadata.get(i)
                if (entry is androidx.media3.extractor.metadata.icy.IcyInfo) {
                    entry.title?.let { applyLiveRadioTitle(it) }
                }
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            mediaMetadata.title?.toString()?.let { applyLiveRadioTitle(it) }
        }


        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady) {
                incomingPlayer?.pause()
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
                ) {
                    if (isCrossfading) cancelActiveCrossfade()
                }
            }
        }

        override fun onIsPlayingChanged(playing: Boolean) {
            if (isStoryPreviewActive) return
            PlayerManager.isPlaying = playing
            if (playing) {
                startProgressReporter()
            } else {
                stopProgressReporter()
                savePlaybackSession(force = true)
            }
            val track = currentTrack ?: return
            val pos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: currentPositionMs
            if (reportedTrackId == track.id) {
                scope.launch {
                    JellyfinManager.reportPlaybackProgress(
                        itemId = track.id,
                        playSessionId = activePlaySessionId,
                        positionMs = pos,
                        isPaused = !playing,
                        eventName = if (playing) "unpause" else "pause"
                    )
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = exoPlayer ?: return
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                val track = currentTrack ?: return
                notifyTrackStopped(durationMs)
                notifyTrackStarted(track, 0L)
                currentPositionMs = 0L
                return
            }
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) return
            val newIdx = player.currentMediaItemIndex
            if (newIdx in queue.indices && newIdx != currentIndex) {
                completeFullQueueGaplessTransition(newIdx)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            if (playbackState == Player.STATE_READY) {
                durationMs = player.duration.coerceAtLeast(0L)
            } else if (playbackState == Player.STATE_ENDED) {
                if (isCrossfading && incomingPlayer != null) {
                    completeCrossfadePromotion()
                } else {
                    handleTrackEnded()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            android.util.Log.e("PlayerManager", "Playback error: ${error.message}", error)
            val player = exoPlayer ?: return
            val failedTrack = currentTrack
            if (failedTrack != null && DownloadManager.isDownloaded(failedTrack.id)) {
                DownloadManager.deleteDownload(failedTrack.id)
                val streamUrl = resolveStreamUrl(failedTrack)
                if (streamUrl != null) {
                    player.stop()
                    player.clearMediaItems()
                    player.setMediaItem(buildMediaItem(failedTrack, Uri.parse(streamUrl)))
                    player.prepare()
                    player.play()
                }
            }
        }
    }
    private fun handleTrackEnded() {
        if (repeatMode == RepeatMode.ONE) {
            val player = exoPlayer ?: return
            val track = currentTrack
            if (track != null) {
                notifyTrackStopped(durationMs)
                notifyTrackStarted(track, 0L)
            }
            player.seekTo(0L)
            currentPositionMs = 0L
            player.play()
            return
        }
        skipNext(fromAutoAdvance = true)
    }
    private fun attachPrimaryListeners(player: ExoPlayer) {
        player.removeListener(primaryPlayerListener)
        player.addListener(primaryPlayerListener)
    }
    private fun buildMediaItem(track: PlayingTrack, uri: Uri): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(formatArtistString(track.artist))
            .setAlbumTitle(track.albumTitle)
            .apply {
                track.imageUrl?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()
        val isHls = uri.toString().contains("TranscodingProtocol=hls", ignoreCase = true)
        return MediaItem.Builder()
            .setUri(uri)
            .setMediaId(track.id.toString())
            .setCustomCacheKey(track.id.toString())
            .apply {
                if (isHls) setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
            }
            .setMediaMetadata(metadata)
            .build()
    }
    private fun updateLockScreenArtwork(track: PlayingTrack) {
        val ctx = appContext ?: return
        val url = track.imageUrl ?: return
        scope.launch(Dispatchers.IO) {
            val loader = Coil.imageLoader(ctx)
            val request = ImageRequest.Builder(ctx)
                .data(url)
                .size(512, 512)
                .allowHardware(false)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                val bmp = result.drawable.toBitmap()
                val stream = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, stream)
                val bytes = stream.toByteArray()
                withContext(Dispatchers.Main.immediate) {
                    val player = exoPlayer ?: return@withContext
                    val idx = player.currentMediaItemIndex
                    if (currentTrack?.id != track.id || idx !in 0 until player.mediaItemCount) return@withContext
                    val currentItem = player.getMediaItemAt(idx)
                    val updatedMeta = currentItem.mediaMetadata.buildUpon()
                        .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                        .build()
                    player.replaceMediaItem(
                        idx,
                        currentItem.buildUpon().setMediaMetadata(updatedMeta).build()
                    )
                }
            }
        }
    }
    private fun buildOrRebuildPlayer(appCtx: Context, cacheLimitMb: Int) {
        cancelActiveCrossfade()
        exoPlayer?.release()
        exoPlayer = null
        runCatching { audioCache?.release() }
        audioCache = null
        activeCacheLimitMb = cacheLimitMb
        val cacheDir = File(appCtx.cacheDir, "playback_audio_cache")
        if (cacheLimitMb <= 0) {
            runCatching { cacheDir.deleteRecursively() }
        }
        exoPlayer = buildSingleExoPlayer(appCtx, cacheLimitMb, attachMainListeners = true)
        exoPlayer?.let { PlaybackService.updateSessionPlayer(it) }
    }
    /* ─────────────────────────── Crossfade Engine ─────────────────────────── */
    private fun resolveCrossfadeDurationMs(current: PlayingTrack, next: PlayingTrack): Long {
        if (current.isVideo || next.isVideo) return 0L
        if (current.albumTitle.equals("Radio", ignoreCase = true) || next.albumTitle.equals("Radio", ignoreCase = true)) return 0L
        return when (AppSettingsManager.crossfadeMode) {
            CrossfadeMode.OFF -> 0L
            CrossfadeMode.MANUAL -> (AppSettingsManager.crossfadeManualSeconds.coerceIn(1, 12)) * 1000L
            CrossfadeMode.AUTOMATIC -> {
                val sameAlbum = !current.albumTitle.isNullOrBlank() &&
                        current.albumTitle.equals(next.albumTitle, ignoreCase = true)
                if (sameAlbum) 0L else 4_000L
            }
        }
    }
    private fun startCrossfadeMonitor() {
        if (monitorJob?.isActive == true) return
        monitorJob = scope.launch {
            while (isActive) {
                val p = exoPlayer
                if (p == null || !p.isPlaying || queue.isEmpty()) {
                    delay(500L)
                    continue
                }
                val rem = if (p.duration > 0L) p.duration - p.currentPosition else 9999L
                val sleepMs = when {
                    isCrossfading || rem in 1L..3_500L -> 35L
                    rem in 3_501L..15_000L -> 150L
                    else -> 500L
                }
                delay(sleepMs)
                tickCrossfade()
            }
        }
    }
    private fun resolveNextCandidate(): Pair<Int, PlayingTrack>? {
        if (queue.isEmpty() || repeatMode == RepeatMode.ONE) return null
        return when {
            currentIndex + 1 < queue.size -> (currentIndex + 1) to queue[currentIndex + 1]
            repeatMode == RepeatMode.ALL -> 0 to queue[0]
            isAutoplayEnabled && autoplayQueue.isNotEmpty() -> -1 to autoplayQueue.first()
            else -> null
        }
    }
    private fun tickCrossfade() {
        val outgoing = exoPlayer ?: return
        if (!outgoing.isPlaying || queue.isEmpty()) return
        val dur = outgoing.duration
        val pos = outgoing.currentPosition
        if (dur <= 0L || pos < 0L) return
        val currTrack = queue.getOrNull(currentIndex) ?: return
        val candidate = resolveNextCandidate() ?: run {
            if (isCrossfading) cancelActiveCrossfade()
            return
        }
        val (nextIdx, nextTrack) = candidate
        val fadeMs = resolveCrossfadeDurationMs(currTrack, nextTrack)
        val remainingMs = dur - pos

        if (fadeMs <= 0L) {
            if (isCrossfading) cancelActiveCrossfade()
            if (remainingMs in 300L..3_000L && outgoing.mediaItemCount == 1) {
                val nextUri = resolveTrackUri(nextTrack)
                if (nextUri != null) {
                    outgoing.addMediaItem(buildMediaItem(nextTrack, nextUri))
                }
            }
            if (remainingMs in 1L..120L) {
                val nextGain = JellyfinManager.getCachedNormalizationMultiplier(nextTrack.id)
                if (nextGain != null && currentSoundCheckGain != nextGain) {
                    currentSoundCheckGain = nextGain
                    outgoing.volume = effectiveGain(nextGain)
                }
            }
            return
        }

        if (!isCrossfading && remainingMs in 300L..fadeMs && dur > fadeMs + 2_000L) {
            beginCrossfade(nextIdx, nextTrack, fromAutoplay = (nextIdx == -1))
        }
        if (isCrossfading) {
            val incoming = incomingPlayer ?: return
            val progress = (1f - (remainingMs.toFloat() / fadeMs.toFloat())).coerceIn(0f, 1f)
            outgoing.volume = ((1f - progress) * effectiveGain(currentSoundCheckGain)).coerceIn(0f, 1f)
            incoming.volume = (progress * effectiveGain(incomingSoundCheckGain)).coerceIn(0f, 1f)
            if (remainingMs <= 120L) {
                completeCrossfadePromotion()
            }
        }
    }
    fun isTrackCachedInPlaybackCache(trackId: UUID): Boolean {
        val cache = audioCache ?: return false
        return runCatching {
            cache.getCachedBytes(trackId.toString(), 0L, Long.MAX_VALUE) > 0L
        }.getOrDefault(false)
    }

    fun isTrackAvailableForPlayback(trackId: UUID): Boolean {
        if (!isOffline) return true
        return DownloadManager.isDownloaded(trackId) || isTrackCachedInPlaybackCache(trackId)
    }

    private fun refreshNetworkState(appCtx: Context) {
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val hasInternet = caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        isOffline = !hasInternet
    }

    private var networkCallbackRegistered = false
    private fun registerNetworkObserver(appCtx: Context) {
        refreshNetworkState(appCtx)
        if (networkCallbackRegistered) return
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    isOffline = false
                    scope.launch {
                        JellyfinManager.flushOfflineScrobbles()
                    }
                }
                override fun onLost(network: android.net.Network) {
                    refreshNetworkState(appCtx)
                }
                override fun onCapabilitiesChanged(
                    network: android.net.Network,
                    networkCapabilities: android.net.NetworkCapabilities
                ) {
                    val hasInternet = networkCapabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    isOffline = !hasInternet
                }
            })
            networkCallbackRegistered = true
        }
    }

    private fun beginCrossfade(
        nextIdx: Int,
        nextTrack: PlayingTrack,
        fromAutoplay: Boolean,
        startPaused: Boolean = false
    ) {
        val appCtx = appContext ?: return
        if (DownloadManager.getLocalFile(nextTrack.id) == null &&
            !isTrackCachedInPlaybackCache(nextTrack.id) &&
            !AppSettingsManager.isStreamingAllowed(appCtx)
        ) {
            return
        }
        val nextUri = resolveTrackUri(nextTrack) ?: return
        cancelActiveCrossfade()
        isCrossfading = true
        crossfadeTargetIndex = nextIdx
        crossfadeFromAutoplay = fromAutoplay
        incomingSoundCheckGain = 1.0f
        fetchAndApplySoundCheck(nextTrack.id, isIncoming = true)
        val secondary = buildSingleExoPlayer(appCtx, activeCacheLimitMb, attachMainListeners = false).apply {
            volume = if (startPaused) effectiveGain(incomingSoundCheckGain) else 0f
            setMediaItem(buildMediaItem(nextTrack, nextUri))
            prepare()
            if (!startPaused) play()
        }
        incomingPlayer = secondary
    }
    private fun completeCrossfadePromotion() {
        val oldPrimary = exoPlayer
        val promoted = incomingPlayer ?: return
        // Capture the finished track's length BEFORE exoPlayer is swapped,
        // otherwise Jellyfin gets the new player's position (~0s) as the stop position.
        val finishedMs = oldPrimary?.duration?.takeIf { it > 0L }
            ?: durationMs.takeIf { it > 0L }
            ?: oldPrimary?.currentPosition?.coerceAtLeast(0L)
            ?: 0L
        val newIndex = crossfadeTargetIndex
        val wasFromAutoplay = crossfadeFromAutoplay
        isCrossfading = false
        incomingPlayer = null
        crossfadeTargetIndex = -1
        crossfadeFromAutoplay = false
        currentSoundCheckGain = incomingSoundCheckGain
        incomingSoundCheckGain = 1.0f
        promoted.volume = effectiveGain(currentSoundCheckGain)
        val mediaAudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        promoted.setAudioAttributes(mediaAudioAttributes, true)
        promoted.setHandleAudioBecomingNoisy(true)
        oldPrimary?.removeListener(primaryPlayerListener)
        attachPrimaryListeners(promoted)
        exoPlayer = promoted
        PlaybackService.updateSessionPlayer(promoted)
        if (wasFromAutoplay && autoplayQueue.isNotEmpty()) {
            val nextAuto = autoplayQueue.first()
            autoplayQueue = autoplayQueue.drop(1)
            val updatedQueue = queue + nextAuto
            val nextIdx = updatedQueue.lastIndex
            queue = updatedQueue
            currentIndex = nextIdx
            currentTrack?.let { prev ->
                if (prev.id != nextAuto.id) {
                    NowPlayingHistory.record(
                        NowPlayingListItem(
                            id = prev.id.toString(),
                            title = prev.title,
                            artist = prev.artist,
                            imageUrl = prev.imageUrl,
                            isExplicit = prev.isExplicit
                        )
                    )
                }
            }
            currentTrack = nextAuto
            notifyTrackStarted(nextAuto, 0L, completedPrevious = true, previousPositionMs = finishedMs)
            currentPositionMs = promoted.currentPosition.coerceAtLeast(0L)
            durationMs = promoted.duration.coerceAtLeast(0L)
            if (autoplayQueue.size < 5) refreshAutoplayQueue(nextAuto.id, force = true)
            prewarmUpcomingCover(updatedQueue, nextIdx)
            updateLockScreenArtwork(nextAuto)
            PlaybackService.refreshCustomLayout()
        }else if (newIndex in queue.indices) {
            val nextQueueTrack = queue[newIndex]
            currentTrack?.let { prev ->
                if (prev.id != nextQueueTrack.id) {
                    NowPlayingHistory.record(
                        NowPlayingListItem(
                            id = prev.id.toString(),
                            title = prev.title,
                            artist = prev.artist,
                            imageUrl = prev.imageUrl,
                            isExplicit = prev.isExplicit
                        )
                    )
                }
            }
            currentIndex = newIndex
            currentTrack = nextQueueTrack
            notifyTrackStarted(nextQueueTrack, 0L, completedPrevious = true, previousPositionMs = finishedMs)
            currentPositionMs = promoted.currentPosition.coerceAtLeast(0L)
            durationMs = promoted.duration.coerceAtLeast(0L)
            prewarmUpcomingCover(queue, newIndex)
            updateLockScreenArtwork(queue[newIndex])
            PlaybackService.refreshCustomLayout()
        }
        oldPrimary?.stop()
        oldPrimary?.release()
    }

    private fun shouldUseFullQueueGapless(tracks: List<PlayingTrack>): Boolean {
        if (tracks.isEmpty()) return false
        if (tracks.any { it.isVideo || it.albumTitle.equals("Radio", ignoreCase = true) }) return false
        return when (AppSettingsManager.crossfadeMode) {
            CrossfadeMode.OFF -> true
            CrossfadeMode.MANUAL -> false
            CrossfadeMode.AUTOMATIC -> {
                // True gapless when playing tracks from the same album
                val firstAlbum = tracks.first().albumTitle
                !firstAlbum.isNullOrBlank() && tracks.all { it.albumTitle.equals(firstAlbum, ignoreCase = true) }
            }
        }
    }

    private fun syncFullQueueToExoPlayer(keepCurrentPlayback: Boolean) {
        val player = exoPlayer ?: return
        if (!shouldUseFullQueueGapless(queue) || currentIndex !in queue.indices) return
        val items = queue.mapNotNull { t ->
            resolveTrackUri(t)?.let { uri -> buildMediaItem(t, uri) }
        }
        if (items.size != queue.size) return

        if (keepCurrentPlayback && player.mediaItemCount > 0) {
            // Replace items before and after currentIndex without interrupting active audio
            val activeIdx = player.currentMediaItemIndex
            if (activeIdx + 1 < player.mediaItemCount) {
                player.removeMediaItems(activeIdx + 1, player.mediaItemCount)
            }
            if (activeIdx > 0) {
                player.removeMediaItems(0, activeIdx)
            }
            if (currentIndex > 0) {
                player.addMediaItems(0, items.subList(0, currentIndex))
            }
            if (currentIndex + 1 < items.size) {
                player.addMediaItems(items.subList(currentIndex + 1, items.size))
            }
        } else {
            player.setMediaItems(items, currentIndex, 0L)
        }
        syncExoRepeatMode()
    }

    private fun completeFullQueueGaplessTransition(newIndex: Int) {
        val player = exoPlayer ?: return
        val nextTrack = queue.getOrNull(newIndex) ?: return
        val finishedMs = durationMs.takeIf { it > 0L } ?: currentPositionMs

        currentTrack?.let { prev ->
            if (prev.id != nextTrack.id) {
                NowPlayingHistory.record(
                    NowPlayingListItem(
                        id = prev.id.toString(),
                        title = prev.title,
                        artist = prev.artist,
                        imageUrl = prev.imageUrl,
                        isExplicit = prev.isExplicit
                    )
                )
            }
        }

        currentIndex = newIndex
        val localDownloadedFile = DownloadManager.getLocalFile(nextTrack.id)
        currentTrack = if (localDownloadedFile != null &&
            localDownloadedFile.extension.lowercase() in listOf("mp3", "ogg", "opus")
        ) {
            nextTrack.copy(isLossless = false, losslessLabel = "High Quality")
        } else {
            nextTrack
        }

        currentPositionMs = 0L
        durationMs = player.duration.coerceAtLeast(0L)
        currentSoundCheckGain = 1.0f
        player.volume = effectiveGain(currentSoundCheckGain)
        fetchAndApplySoundCheck(nextTrack.id, isIncoming = false)

        savePlaybackSession(force = true)
        notifyTrackStarted(nextTrack, 0L, completedPrevious = true, previousPositionMs = finishedMs)
        prewarmUpcomingCover(queue, newIndex)
        updateLockScreenArtwork(nextTrack)
        PlaybackService.refreshCustomLayout()
        scope.launch {
            JellyfinManager.syncTrackFavoriteStatus(nextTrack.id)
            PlaybackService.refreshCustomLayout()
        }
    }

    private fun cancelActiveCrossfade() {
        isCrossfading = false
        crossfadeTargetIndex = -1
        crossfadeFromAutoplay = false
        incomingPlayer?.stop()
        incomingPlayer?.release()
        incomingPlayer = null
        incomingSoundCheckGain = 1.0f
        exoPlayer?.volume = effectiveGain(currentSoundCheckGain)
    }
    /* ─────────────────────────── Playback Controls ─────────────────────────── */
    private fun resolveStreamUrl(track: PlayingTrack): String? {
        return when {
            track.isVideo -> JellyfinManager.getMusicVideoStreamUrl(track.id)
            track.albumTitle.equals("Radio", ignoreCase = true) -> JellyfinManager.getRadioStreamUrl(track.id)
            else -> JellyfinManager.getDirectStreamUrl(track.id)
        }
    }
    private fun resolveTrackUri(track: PlayingTrack): Uri? {
        val localFile = DownloadManager.getLocalFile(track.id)
        if (localFile != null) {
            return Uri.fromFile(localFile)
        }
        if (!isTrackCachedInPlaybackCache(track.id) && !AppSettingsManager.isStreamingAllowed(appContext)) {
            appContext?.let { ctx ->
                Toast.makeText(
                    ctx,
                    "Mobile Data Streaming is turned off in Settings",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return null
        }
        return resolveStreamUrl(track)?.let { Uri.parse(it) }
    }
    private fun prewarmUpcomingCover(tracks: List<PlayingTrack>, index: Int) {
        val ctx = appContext ?: return
        tracks.getOrNull(index)?.imageUrl?.let { AnimatedCoverManager.prewarm(ctx, it) }
        if (tracks.size > 1) {
            val nextIdx = (index + 1) % tracks.size
            tracks.getOrNull(nextIdx)?.imageUrl?.let { AnimatedCoverManager.prewarm(ctx, it) }
        } else if (isAutoplayEnabled && autoplayQueue.isNotEmpty()) {
            autoplayQueue.first().imageUrl?.let { AnimatedCoverManager.prewarm(ctx, it) }
        }
    }
    /** Updates active track metadata/UI/lyrics when a connected cast receiver advances on its own. */
    fun syncRemoteTrack(index: Int) {
        if (index !in queue.indices || index == currentIndex) return
        val nextTrack = queue[index]
        val prevTrack = currentTrack
        if (prevTrack != null && prevTrack.id != nextTrack.id) {
            NowPlayingHistory.record(
                NowPlayingListItem(
                    id = prevTrack.id.toString(),
                    title = prevTrack.title,
                    artist = prevTrack.artist,
                    imageUrl = prevTrack.imageUrl,
                    isExplicit = prevTrack.isExplicit
                )
            )
        }
        currentIndex = index
        currentTrack = nextTrack
        currentPositionMs = 0L
        durationMs = 0L
        notifyTrackStarted(nextTrack, 0L, completedPrevious = true)
        prewarmUpcomingCover(queue, index)
        updateLockScreenArtwork(nextTrack)
        PlaybackService.refreshCustomLayout()
        scope.launch {
            JellyfinManager.syncTrackFavoriteStatus(nextTrack.id)
            PlaybackService.refreshCustomLayout()
        }
    }

    /** Promotes an autoplay track to currentTrack without re-sending PlayNow to the cast receiver. */
    fun syncRemoteAutoplayTrack(autoplayIndex: Int) {
        if (autoplayIndex !in autoplayQueue.indices) return
        val nextTrack = autoplayQueue[autoplayIndex]
        autoplayQueue = autoplayQueue.drop(autoplayIndex + 1)
        val updatedQueue = queue + nextTrack
        queue = updatedQueue
        syncRemoteTrack(updatedQueue.lastIndex)
        if (autoplayQueue.size < 5) {
            refreshAutoplayQueue(nextTrack.id, force = true)
        }
    }

    /** Appends and displays a track reported by the cast receiver when it wasn't in the local queue. */
    fun syncRemoteExternalTrack(track: PlayingTrack) {
        if (currentTrack?.id == track.id) return
        val updatedQueue = queue + track
        queue = updatedQueue
        syncRemoteTrack(updatedQueue.lastIndex)
    }

    private data class SavedMainPlaybackState(
        val queue: List<PlayingTrack>,
        val currentIndex: Int,
        val currentTrack: PlayingTrack?,
        val positionMs: Long,
        val durationMs: Long,
        val wasPlaying: Boolean
    )

    private var savedBeforeStory: SavedMainPlaybackState? = null
    private var isStoryPreviewActive = false
    private var storyCurrentPlayer: ExoPlayer? = null
    private var storyIncomingGain: Float = 1.0f
    private var storyMuted: Boolean = false
    private var storyFadeJob: Job? = null
    private val storyOutgoingPlayers = mutableListOf<ExoPlayer>()

    private const val STORY_CROSSFADE_MS = 3_000L

    fun playStoryPreview(track: PlayingTrack, muted: Boolean = false) {
        val appCtx = appContext ?: return
        val mainPlayer = exoPlayer ?: return
        storyMuted = muted

        if (!isStoryPreviewActive) {
            val livePos = mainPlayer.currentPosition.takeIf { it > 0L } ?: currentPositionMs
            savedBeforeStory = SavedMainPlaybackState(
                queue = queue,
                currentIndex = currentIndex,
                currentTrack = currentTrack,
                positionMs = livePos,
                durationMs = durationMs,
                wasPlaying = isPlaying
            )
            isStoryPreviewActive = true
            cancelActiveCrossfade()
            mainPlayer.pause()
        }

        val mediaUri = resolveTrackUri(track) ?: return
        val targetGain = effectiveGain(
            JellyfinManager.getCachedNormalizationMultiplier(track.id) ?: 1.0f
        )
        storyIncomingGain = targetGain

        val incoming = buildSingleExoPlayer(appCtx, activeCacheLimitMb, attachMainListeners = false).apply {
            val mediaAudioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
            // Keep handleAudioFocus = false so incoming does not pause the outgoing player mid-crossfade
            setAudioAttributes(mediaAudioAttributes, false)
            setHandleAudioBecomingNoisy(true)
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            setMediaItem(buildMediaItem(track, mediaUri), 30_000L)
            prepare()
            play()
        }

        storyCurrentPlayer?.let { outgoing ->
            if (!storyOutgoingPlayers.contains(outgoing)) {
                storyOutgoingPlayers.add(outgoing)
            }
        }
        storyCurrentPlayer = incoming
        startStoryCrossfadeLoop()
    }

    private fun startStoryCrossfadeLoop() {
        storyFadeJob?.cancel()
        storyFadeJob = scope.launch {
            // Wait until the incoming player is actually ready and playing before starting the 3s crossfade
            val readyDeadline = android.os.SystemClock.elapsedRealtime() + 4_000L
            while (isActive) {
                val active = storyCurrentPlayer ?: break
                if (active.playbackState == Player.STATE_READY && active.isPlaying) break
                if (android.os.SystemClock.elapsedRealtime() >= readyDeadline) break
                delay(30L)
            }

            val startElapsed = android.os.SystemClock.elapsedRealtime()
            val outgoingStartVols = storyOutgoingPlayers.associateWith { p ->
                runCatching { p.volume }.getOrDefault(0f)
            }
            while (isActive) {
                val active = storyCurrentPlayer
                val elapsed = android.os.SystemClock.elapsedRealtime() - startElapsed
                val progress = (elapsed.toFloat() / STORY_CROSSFADE_MS.toFloat()).coerceIn(0f, 1f)
                // Quadratic curve so the 3s overlap is smooth and clearly audible to human ears
                val fadeInCurve = progress * progress
                val fadeOutCurve = (1f - progress) * (1f - progress)
                val targetVol = if (storyMuted) 0f else storyIncomingGain

                runCatching {
                    active?.volume = (targetVol * fadeInCurve).coerceIn(0f, 1f)
                }

                val finishedOutgoing = mutableListOf<ExoPlayer>()
                for (out in storyOutgoingPlayers) {
                    val startVol = outgoingStartVols[out] ?: 0f
                    val nextVol = if (storyMuted) 0f else (startVol * fadeOutCurve).coerceIn(0f, 1f)
                    runCatching { out.volume = nextVol }
                    if (progress >= 1f) {
                        runCatching {
                            out.stop()
                            out.release()
                        }
                        finishedOutgoing.add(out)
                    }
                }
                storyOutgoingPlayers.removeAll(finishedOutgoing)

                if (progress >= 1f) break
                delay(30L)
            }
        }
    }

    fun setStoryPreviewMuted(muted: Boolean) {
        storyMuted = muted
        if (!isStoryPreviewActive) return
        val targetVol = if (muted) 0f else storyIncomingGain
        runCatching { storyCurrentPlayer?.volume = targetVol }
        if (muted) {
            storyOutgoingPlayers.forEach { out -> runCatching { out.volume = 0f } }
        }
    }

    fun stopStoryPreview() {
        if (!isStoryPreviewActive) return
        isStoryPreviewActive = false
        storyFadeJob?.cancel()
        storyFadeJob = null

        runCatching {
            storyCurrentPlayer?.stop()
            storyCurrentPlayer?.release()
        }
        storyCurrentPlayer = null

        storyOutgoingPlayers.forEach { out ->
            runCatching {
                out.stop()
                out.release()
            }
        }
        storyOutgoingPlayers.clear()

        val saved = savedBeforeStory
        savedBeforeStory = null
        val mainPlayer = exoPlayer ?: return
        mainPlayer.volume = effectiveGain(currentSoundCheckGain)

        if (saved != null && saved.queue.isNotEmpty() && saved.currentTrack != null) {
            queue = saved.queue
            currentIndex = saved.currentIndex.coerceIn(0, saved.queue.lastIndex)
            currentTrack = saved.currentTrack
            currentPositionMs = saved.positionMs
            durationMs = saved.durationMs
            syncExoRepeatMode()
            if (saved.wasPlaying) {
                mainPlayer.play()
            } else {
                mainPlayer.pause()
            }
            PlaybackService.refreshCustomLayout()
        } else {
            syncExoRepeatMode()
        }
    }

    fun playTracks(tracks: List<PlayingTrack>, startIndex: Int = 0, completedPrevious: Boolean = false) {
        val player = exoPlayer ?: return
        if (tracks.isEmpty() || startIndex !in tracks.indices) return

        val effectiveTracks: List<PlayingTrack>
        val effectiveStartIndex: Int
        if (isOffline) {
            val requestedTrack = tracks[startIndex]
            val playable = tracks.filter { isTrackAvailableForPlayback(it.id) }
            if (playable.isEmpty()) {
                appContext?.let {
                    Toast.makeText(it, "No downloaded or cached tracks available offline", Toast.LENGTH_SHORT).show()
                }
                return
            }
            val directIdx = playable.indexOfFirst { it.id == requestedTrack.id }
            effectiveTracks = playable
            effectiveStartIndex = if (directIdx >= 0) {
                directIdx
            } else {
                // Jump forward to the first available track at or after startIndex
                val afterIds = tracks.drop(startIndex).map { it.id }.toSet()
                playable.indexOfFirst { it.id in afterIds }.takeIf { it >= 0 } ?: 0
            }
        } else {
            effectiveTracks = tracks
            effectiveStartIndex = startIndex
        }

        val track = effectiveTracks[effectiveStartIndex]
        cancelActiveCrossfade()
        queue = effectiveTracks
        currentIndex = effectiveStartIndex
        currentTrack?.let { prev ->
            if (prev.id != track.id) {
                NowPlayingHistory.record(
                    NowPlayingListItem(
                        id = prev.id.toString(),
                        title = prev.title,
                        artist = prev.artist,
                        imageUrl = prev.imageUrl,
                        isExplicit = prev.isExplicit
                    )
                )
            }
        }
        notifyTrackStarted(track, 0L, completedPrevious = completedPrevious)
        activeRadioStationName = if (track.albumTitle.equals("Radio", ignoreCase = true)) track.title else null
        val localDownloadedFile = DownloadManager.getLocalFile(track.id)
        val effectiveTrack = if (localDownloadedFile != null &&
            localDownloadedFile.extension.lowercase() in listOf("mp3", "ogg", "opus")
        ) {
            track.copy(
                isLossless = false,
                losslessLabel = "High Quality"
            )
        } else {
            track
        }
        currentTrack = effectiveTrack
        currentPositionMs = 0L
        durationMs = 0L

        if (isAutoplayEnabled) {
            val seedId = effectiveTracks.lastOrNull()?.id ?: track.id
            refreshAutoplayQueue(seedId)
        }
        prewarmUpcomingCover(effectiveTracks, effectiveStartIndex)
        if (PcCastManager.isConnected) {
            PcCastManager.sendFullState(startPositionMs = 0L, autoPlay = true)
            updateLockScreenArtwork(track)
            PlaybackService.refreshCustomLayout()
            return
        }
        appContext?.let { connectMediaController(it) }
        val initialCachedGain = JellyfinManager.getCachedNormalizationMultiplier(track.id)
        currentSoundCheckGain = initialCachedGain ?: 1.0f
        player.volume = effectiveGain(currentSoundCheckGain)

        if (track.albumTitle.equals("Radio", ignoreCase = true)) {
            if (!AppSettingsManager.isStreamingAllowed(appContext)) {
                appContext?.let { ctx ->
                    Toast.makeText(
                        ctx,
                        "Mobile Data Streaming is turned off in Settings",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                return
            }
            scope.launch {
                val directUrl = JellyfinManager.resolveDirectRadioUrl(track.id) ?: return@launch
                if (currentTrack?.id != track.id) return@launch
                player.stop()
                player.clearMediaItems()
                player.setMediaItem(buildMediaItem(track, Uri.parse(directUrl)))
                player.prepare()
                player.play()
            }
        } else {
            val mediaUri = resolveTrackUri(track) ?: return
            if (AppSettingsManager.soundCheckEnabled && effectiveTracks.size > 1) {
                scope.launch {
                    JellyfinManager.prefetchNormalizationMultipliers(effectiveTracks.map { it.id })
                }
            }
            player.stop()
            player.clearMediaItems()
            if (shouldUseFullQueueGapless(effectiveTracks)) {
                syncFullQueueToExoPlayer(keepCurrentPlayback = false)
            } else {
                player.setMediaItem(buildMediaItem(track, mediaUri))
                syncExoRepeatMode()
            }
            player.prepare()

            if (AppSettingsManager.soundCheckEnabled &&
                JellyfinManager.getCachedNormalizationMultiplier(track.id) == null
            ) {
                scope.launch {
                    val resolvedGain = kotlinx.coroutines.withTimeoutOrNull(350L) {
                        JellyfinManager.getTrackNormalizationMultiplier(track.id)
                    } ?: 1.0f
                    if (currentTrack?.id == track.id) {
                        currentSoundCheckGain = resolvedGain
                        processorTargetGain = effectiveGain(resolvedGain)
                        if (!isCrossfading) player.volume = processorTargetGain
                        player.play()
                    }
                }
            } else {
                fetchAndApplySoundCheck(track.id, isIncoming = false)
                player.play()
            }
        }
        savePlaybackSession(force = true)
        updateLockScreenArtwork(track)
        PlaybackService.refreshCustomLayout()
        scope.launch {
            JellyfinManager.syncTrackFavoriteStatus(track.id)
            PlaybackService.refreshCustomLayout()
        }
    }

    /** Takes over a queue started from the car, so skip, history and resume work. Main thread only. */
    fun adoptCarQueue(
        items: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long
    ): androidx.media3.session.MediaSession.MediaItemsWithStartPosition {
        val playable = items.mapNotNull { item ->
            val id = runCatching { UUID.fromString(item.mediaId.removePrefix("auto_track:")) }.getOrNull()
                ?: return@mapNotNull null
            val meta = item.mediaMetadata
            val label = meta.subtitle?.toString()
            val track = PlayingTrack(
                id = id,
                title = meta.title?.toString() ?: "Unknown",
                artist = meta.artist?.toString() ?: "Unknown Artist",
                albumTitle = meta.albumTitle?.toString() ?: "",
                imageUrl = meta.artworkUri?.toString(),
                isLossless = label?.contains("Lossless") == true,
                losslessLabel = label,
                audioDetails = null,
                isExplicit = meta.extras?.containsKey(
                    androidx.media3.session.MediaConstants.EXTRAS_KEY_IS_EXPLICIT
                ) == true,
                isVideo = false
            )
            val uri = resolveTrackUri(track) ?: return@mapNotNull null
            Triple(track, buildMediaItem(track, uri).buildUpon().setMediaMetadata(meta).build(), item.mediaId)
        }
        if (playable.isEmpty()) {
            return androidx.media3.session.MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L)
        }
        val wantedId = items.getOrNull(startIndex)?.mediaId
        val index = playable.indexOfFirst { it.third == wantedId }.coerceAtLeast(0)
        val position = startPositionMs.coerceAtLeast(0L)
        val track = playable[index].first

        cancelActiveCrossfade()
        queue = playable.map { it.first }
        currentIndex = index
        currentTrack = track
        currentPositionMs = position
        durationMs = 0L
        isShuffleEnabled = false
        activeRadioStationName = null
        syncExoRepeatMode()
        notifyTrackStarted(track, position)
        if (isAutoplayEnabled) refreshAutoplayQueue(queue.last().id)
        PlaybackService.refreshCustomLayout()

        return androidx.media3.session.MediaSession.MediaItemsWithStartPosition(
            playable.map { it.second },
            index,
            position
        )
    }

    /** The saved queue, for when the car asks to resume. Main thread only. */
    fun resumptionItems(): androidx.media3.session.MediaSession.MediaItemsWithStartPosition? {
        val track = queue.getOrNull(currentIndex) ?: return null
        val uri = resolveTrackUri(track) ?: return null
        var items = listOf(buildMediaItem(track, uri))
        var index = 0
        val all = queue.mapNotNull { t -> resolveTrackUri(t)?.let { buildMediaItem(t, it) } }
        if (all.size == queue.size) {
            items = all
            index = currentIndex
        }
        return androidx.media3.session.MediaSession.MediaItemsWithStartPosition(
            items, index, currentPositionMs.coerceAtLeast(0L)
        )
    }

    fun togglePlayPause() {
        if (PcCastManager.isConnected) {
            PcCastManager.sendPlayPause()
            return
        }
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            incomingPlayer?.pause()
        } else {
            // If session was restored before JellyfinManager initialized, prepare now on first Play tap
            if (player.mediaItemCount == 0 && currentTrack != null) {
                val track = currentTrack!!
                val mediaUri = resolveTrackUri(track) ?: return
                val resumePos = currentPositionMs.coerceAtLeast(0L)
                if (shouldUseFullQueueGapless(queue)) {
                    val items = queue.mapNotNull { t ->
                        resolveTrackUri(t)?.let { uri -> buildMediaItem(t, uri) }
                    }
                    if (items.size == queue.size && currentIndex in queue.indices) {
                        player.setMediaItems(items, currentIndex, resumePos)
                    } else {
                        player.setMediaItem(buildMediaItem(track, mediaUri), resumePos)
                    }
                } else {
                    player.setMediaItem(buildMediaItem(track, mediaUri), resumePos)
                }
                syncExoRepeatMode()
                player.prepare()
            }
            player.play()
            if (isCrossfading) incomingPlayer?.play()
        }
    }

    fun skipNext(fromAutoAdvance: Boolean = false) {
        if (queue.isEmpty()) return
        cancelActiveCrossfade()
        val player = exoPlayer
        when {
            // 1. More playable tracks left in the active queue
            (currentIndex + 1 until queue.size).any { isTrackAvailableForPlayback(queue[it].id) } -> {
                val nextIdx = (currentIndex + 1 until queue.size).first { isTrackAvailableForPlayback(queue[it].id) }
                if (!PcCastManager.isConnected && player != null && player.mediaItemCount == queue.size && nextIdx in 0 until player.mediaItemCount) {
                    player.seekTo(nextIdx, 0L)
                    completeFullQueueGaplessTransition(nextIdx)
                    if (!player.isPlaying) player.play()
                } else {
                    playTracks(queue, nextIdx, completedPrevious = fromAutoAdvance)
                }
            }
            // 2. End of queue + Repeat All -> wrap back to start
            repeatMode == RepeatMode.ALL -> {
                if (!PcCastManager.isConnected && player != null && player.mediaItemCount == queue.size && player.mediaItemCount > 0) {
                    player.seekTo(0, 0L)
                    completeFullQueueGaplessTransition(0)
                    if (!player.isPlaying) player.play()
                } else {
                    playTracks(queue, 0, completedPrevious = fromAutoAdvance)
                }
            }
            // 3. End of queue + Autoplay ON -> append similar track onto queue so Previous works
            isAutoplayEnabled && autoplayQueue.isNotEmpty() -> {
                val nextAuto = autoplayQueue.first()
                autoplayQueue = autoplayQueue.drop(1)
                val updatedQueue = queue + nextAuto
                val nextIdx = updatedQueue.lastIndex
                val nextUri = if (!PcCastManager.isConnected) resolveTrackUri(nextAuto) else null
                if (player != null && nextUri != null && player.mediaItemCount == queue.size) {
                    queue = updatedQueue
                    player.addMediaItem(buildMediaItem(nextAuto, nextUri))
                    player.seekTo(nextIdx, 0L)
                    completeFullQueueGaplessTransition(nextIdx)
                    if (!player.isPlaying) player.play()
                } else {
                    playTracks(updatedQueue, nextIdx, completedPrevious = fromAutoAdvance)
                }
                if (autoplayQueue.size < 5) {
                    refreshAutoplayQueue(nextAuto.id, force = true)
                }
            }
            // 4. End of queue + Repeat Off + Autoplay Off -> stop cleanly (or restart if user manually hit Next)
            else -> {
                if (!fromAutoAdvance) {
                    playTracks(queue, 0)
                } else {
                    notifyTrackStopped(durationMs)
                    exoPlayer?.pause()
                    exoPlayer?.seekTo(0L)
                    currentPositionMs = 0L
                }
            }
        }
    }

    fun skipPrevious() {
        if (PcCastManager.isConnected) {
            if (PcCastManager.remotePositionMs > 3000L || queue.isEmpty()) {
                currentPositionMs = 0L
                PcCastManager.sendSeek(0L)
            } else {
                val prevIndex = if (currentIndex - 1 < 0) queue.lastIndex else currentIndex - 1
                playTracks(queue, prevIndex)
            }
            return
        }
        val player = exoPlayer ?: return
        cancelActiveCrossfade()
        if (player.currentPosition > 3000L || queue.isEmpty()) {
            player.seekTo(0L)
        } else {
            val prevIndex = ((currentIndex - 1 downTo 0) + (queue.lastIndex downTo currentIndex + 1))
                .firstOrNull { isTrackAvailableForPlayback(queue[it].id) }
                ?: if (currentIndex - 1 < 0) queue.lastIndex else currentIndex - 1
            if (player.mediaItemCount == queue.size && prevIndex in 0 until player.mediaItemCount) {
                player.seekTo(prevIndex, 0L)
                completeFullQueueGaplessTransition(prevIndex)
                if (!player.isPlaying) player.play()
            } else {
                playTracks(queue, prevIndex)
            }
        }
    }

    fun seekToFraction(fraction: Float) {
        if (currentTrack?.albumTitle.equals("Radio", ignoreCase = true)) return
        if (PcCastManager.isConnected) {
            val dur = PcCastManager.remoteDurationMs.takeIf { it > 0L } ?: durationMs
            if (dur > 0L) {
                val targetMs = (fraction.coerceIn(0f, 1f) * dur).toLong()
                currentPositionMs = targetMs
                PcCastManager.sendSeek(targetMs)
            }
            return
        }
        val player = exoPlayer ?: return
        if (durationMs > 0L) {
            if (isCrossfading) cancelActiveCrossfade()
            val targetMs = (fraction.coerceIn(0f, 1f) * durationMs).toLong()
            player.seekTo(targetMs)
            currentPositionMs = targetMs
            savePlaybackSession(force = true)
            currentTrack?.let { track ->
                scope.launch {
                    JellyfinManager.reportPlaybackProgress(
                        itemId = track.id,
                        playSessionId = activePlaySessionId,
                        positionMs = targetMs,
                        isPaused = !player.isPlaying,
                        eventName = "seek"
                    )
                }
            }
        }
    }

    fun syncProgress() {
        if (PcCastManager.isConnected) {
            isPlaying = PcCastManager.remoteIsPlaying
            currentPositionMs = PcCastManager.remotePositionMs
            if (PcCastManager.remoteDurationMs > 0L) {
                durationMs = PcCastManager.remoteDurationMs
            }
            return
        }
        val player = exoPlayer ?: return
        currentPositionMs = player.currentPosition.coerceAtLeast(0L)
        if (player.duration > 0L) {
            durationMs = player.duration
        }
        if (player.isPlaying) {
            savePlaybackSession(force = false)
        }
    }

    fun removeQueueItem(index: Int) {
        if (index !in queue.indices || index == currentIndex) return
        if (isCrossfading && crossfadeTargetIndex == index) cancelActiveCrossfade()
        val mutable = queue.toMutableList().apply { removeAt(index) }
        queue = mutable
        if (index < currentIndex) {
            currentIndex = (currentIndex - 1).coerceAtLeast(0)
        }
        savePlaybackSession(force = true)
        prewarmUpcomingCover(mutable, currentIndex)
        syncFullQueueToExoPlayer(keepCurrentPlayback = true)
    }

    fun clearUpcomingQueue() {
        if (queue.isEmpty() || currentIndex !in queue.indices) return
        if (isCrossfading) cancelActiveCrossfade()
        val kept = queue.take(currentIndex + 1)
        queue = kept
        savePlaybackSession(force = true)
        syncFullQueueToExoPlayer(keepCurrentPlayback = true)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        if (fromIndex !in queue.indices || toIndex !in queue.indices) return
        if (isCrossfading) cancelActiveCrossfade()
        val mutable = queue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        queue = mutable
        if (fromIndex == currentIndex) {
            currentIndex = toIndex
        } else if (fromIndex < currentIndex && toIndex >= currentIndex) {
            currentIndex -= 1
        } else if (fromIndex > currentIndex && toIndex <= currentIndex) {
            currentIndex += 1
        }
        savePlaybackSession(force = true)
        prewarmUpcomingCover(mutable, currentIndex)
        syncFullQueueToExoPlayer(keepCurrentPlayback = true)
    }

    fun playNext(tracks: List<PlayingTrack>) {
        if (tracks.isEmpty()) return
        val distinctTracks = tracks.distinctBy { it.id }
        if (queue.isEmpty() || currentIndex < 0) {
            playTracks(distinctTracks, 0)
            return
        }
        if (isCrossfading) cancelActiveCrossfade()
        val incomingIds = distinctTracks.map { it.id }.toSet()
        val head = queue.take(currentIndex + 1)
        val filteredUpcoming = queue.drop(currentIndex + 1).filterNot { it.id in incomingIds }
        val updatedQueue = head + distinctTracks + filteredUpcoming
        queue = updatedQueue
        savePlaybackSession(force = true)
        prewarmUpcomingCover(updatedQueue, currentIndex)
        syncFullQueueToExoPlayer(keepCurrentPlayback = true)
    }

    fun addToQueue(tracks: List<PlayingTrack>) {
        if (tracks.isEmpty()) return
        val distinctTracks = tracks.distinctBy { it.id }
        if (queue.isEmpty() || currentIndex < 0) {
            playTracks(distinctTracks, 0)
            return
        }
        if (isCrossfading) cancelActiveCrossfade()
        val incomingIds = distinctTracks.map { it.id }.toSet()
        val head = queue.take(currentIndex + 1)
        val filteredUpcoming = queue.drop(currentIndex + 1).filterNot { it.id in incomingIds }
        val updatedQueue = head + filteredUpcoming + distinctTracks
        queue = updatedQueue
        savePlaybackSession(force = true)
        prewarmUpcomingCover(updatedQueue, currentIndex)
        syncFullQueueToExoPlayer(keepCurrentPlayback = true)
        if (isAutoplayEnabled) {
            refreshAutoplayQueue(updatedQueue.last().id, force = true)
        }
    }
}
