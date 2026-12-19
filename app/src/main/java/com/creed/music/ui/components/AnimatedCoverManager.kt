package com.creed.music

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

@OptIn(UnstableApi::class)
object AnimatedCoverManager {
    var isNowPlayingOpen by mutableStateOf(false)
    private val verifiedMp4Urls = mutableMapOf<String, String?>()
    private val prewarmedUrls = mutableSetOf<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Keep up to 2 warm ExoPlayer instances so opening/closing screens never blocks on MediaCodec init/release
    private val playerPool = ArrayDeque<ExoPlayer>()
    private const val MAX_POOL_SIZE = 2

    @Volatile
    private var simpleCache: SimpleCache? = null

    fun acquirePlayer(context: Context): ExoPlayer {
        synchronized(playerPool) {
            if (playerPool.isNotEmpty()) {
                return playerPool.removeFirst()
            }
        }
        val appCtx = context.applicationContext
        val renderersFactory = DefaultRenderersFactory(appCtx)
            .setEnableDecoderFallback(true)
        val cacheFactory = getCacheDataSourceFactory(appCtx)
        return ExoPlayer.Builder(appCtx, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheFactory))
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
            }
    }

    fun recyclePlayer(player: ExoPlayer) {
        player.playWhenReady = false
        player.stop()
        player.clearMediaItems()
        player.setVideoTextureView(null)

        val shouldRelease = synchronized(playerPool) {
            if (playerPool.size < MAX_POOL_SIZE) {
                playerPool.addLast(player)
                false
            } else {
                true
            }
        }
        if (shouldRelease) {
            player.release()
        }
    }

    fun getCacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val appCtx = context.applicationContext
        val cache = simpleCache ?: synchronized(this) {
            simpleCache ?: SimpleCache(
                File(appCtx.cacheDir, "motion_covers"),
                LeastRecentlyUsedCacheEvictor(250L * 1024L * 1024L),
                StandaloneDatabaseProvider(appCtx)
            ).also { simpleCache = it }
        }
        val upstreamFactory = DefaultDataSource.Factory(appCtx, DefaultHttpDataSource.Factory())
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun prewarm(context: Context, imageUrl: String?) {
        if (!AppSettingsManager.animatedArtEnabled) return
        if (AppSettingsManager.shouldRestrictBackgroundData(context)) return
        val appCtx = context.applicationContext
        scope.launch {
            val mp4Url = resolveMotionCoverUrl(imageUrl) ?: return@launch
            synchronized(prewarmedUrls) {
                if (!prewarmedUrls.add(mp4Url)) return@launch
            }
            try {
                val dataSource = getCacheDataSourceFactory(appCtx).createDataSource()
                val dataSpec = DataSpec(Uri.parse(mp4Url))
                CacheWriter(dataSource, dataSpec, null, null).cache()
            } catch (_: Throwable) {
                synchronized(prewarmedUrls) {
                    prewarmedUrls.remove(mp4Url)
                }
            }
        }
    }

    suspend fun resolveMotionCoverUrl(imageUrl: String?): String? {
        if (imageUrl.isNullOrBlank()) return null

        val offlineMatch = Regex("([a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}|[a-fA-F0-9]{32})")
            .find(imageUrl)?.groupValues?.getOrNull(1)
        if (offlineMatch != null) {
            val offlineFile = DownloadManager.getOfflineMotionCoverFile(offlineMatch)
            if (offlineFile != null) {
                return Uri.fromFile(offlineFile).toString()
            }
        }

        val itemId = Regex("/Items/([a-fA-F0-9\\-]{32,36})/Images/", RegexOption.IGNORE_CASE)
            .find(imageUrl)?.groupValues?.getOrNull(1)
            ?: offlineMatch
            ?: return null

        val baseUrl = JellyfinManager.api?.baseUrl?.trimEnd('/') ?: return null
        val candidateUrl = "$baseUrl/MotionCover/$itemId"

        if (verifiedMp4Urls.containsKey(candidateUrl)) {
            return verifiedMp4Urls[candidateUrl]
        }

        return withContext(Dispatchers.IO) {
            try {
                val conn = (URL(candidateUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Range", "bytes=0-1")
                    connectTimeout = 2500
                    readTimeout = 2500
                }
                val code = conn.responseCode
                conn.disconnect()
                val valid = if (code in 200..299) candidateUrl else null
                verifiedMp4Urls[candidateUrl] = valid
                valid
            } catch (_: Throwable) {
                verifiedMp4Urls[candidateUrl] = null
                null
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun SingleAnimatedCover(
    ownerId: String,
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    startupDelayMs: Long = 0L
) {
    val context = LocalContext.current
    var mp4Url by remember(imageUrl) { mutableStateOf<String?>(null) }
    var firstFrameRendered by remember(imageUrl) { mutableStateOf(false) }

    val restrictData = AppSettingsManager.shouldRestrictBackgroundData(context)
    val hasOfflineMotion = remember(imageUrl) {
        val id = imageUrl?.let {
            Regex("([a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}|[a-fA-F0-9]{32})")
                .find(it)?.groupValues?.getOrNull(1)
        }
        id != null && DownloadManager.getOfflineMotionCoverFile(id) != null
    }
    val animatedArtOn = AppSettingsManager.animatedArtEnabled && (!restrictData || hasOfflineMotion)
    val reduceMotion = AppSettingsManager.reduceNowPlayingMotion
    val isNowPlaying = ownerId.startsWith("now_playing")
    val isActivePlayback = animatedArtOn && (!AnimatedCoverManager.isNowPlayingOpen || isNowPlaying)

    // Smooth crossfade once the first decoded frame is ready
    val videoAlpha by animateFloatAsState(
        targetValue = if (firstFrameRendered && animatedArtOn) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "motion_cover_fade"
    )

    LaunchedEffect(imageUrl, startupDelayMs, animatedArtOn) {
        firstFrameRendered = false
        mp4Url = null
        if (!animatedArtOn) return@LaunchedEffect
        if (startupDelayMs > 0L) {
            delay(startupDelayMs)
        }
        mp4Url = AnimatedCoverManager.resolveMotionCoverUrl(imageUrl)
    }

    Box(modifier = modifier) {
        StaticOriginalImage(
            imageUrl = imageUrl,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = Modifier.fillMaxSize()
        )

        val activeVideoUrl = mp4Url
        if (activeVideoUrl != null && animatedArtOn) {
            val exoPlayer = remember(activeVideoUrl) {
                AnimatedCoverManager.acquirePlayer(context).apply {
                    setMediaItem(MediaItem.fromUri(activeVideoUrl))
                    prepare()
                }
            }

            LaunchedEffect(exoPlayer, isActivePlayback, reduceMotion, isNowPlaying) {
                val speed = if (isNowPlaying && reduceMotion) 0.5f else 1.0f
                exoPlayer.playbackParameters = PlaybackParameters(speed)
                exoPlayer.playWhenReady = isActivePlayback
                if (isActivePlayback) {
                    exoPlayer.play()
                } else {
                    exoPlayer.pause()
                }
            }

            DisposableEffect(exoPlayer) {
                val listener = object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        firstFrameRendered = true
                    }
                }
                exoPlayer.addListener(listener)
                onDispose {
                    exoPlayer.removeListener(listener)
                    AnimatedCoverManager.recyclePlayer(exoPlayer)
                }
            }

            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        isOpaque = false
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        exoPlayer.setVideoTextureView(this)
                    }
                },
                update = { textureView ->
                    exoPlayer.setVideoTextureView(textureView)
                    if (firstFrameRendered && !textureView.isOpaque) {
                        textureView.isOpaque = true
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(videoAlpha)
            )
        }
    }
}
@Composable
fun StaticOriginalImage(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    colorFilter: ColorFilter? = null,
    maxSizePx: Int = 1000
) {
    if (imageUrl != null) {
        val context = LocalContext.current
        val effectiveMaxPx = if (AppSettingsManager.mobileDataSaverEnabled) {
            maxSizePx.coerceAtMost(280)
        } else {
            maxSizePx
        }
        val effectiveQuality = if (AppSettingsManager.mobileDataSaverEnabled) 65 else 90
        val sizedUrl = remember(imageUrl, effectiveMaxPx, effectiveQuality) {
            if (imageUrl.contains("/Images/") && !imageUrl.contains("maxWidth=")) {
                val sep = if (imageUrl.contains("?")) "&" else "?"
                "${imageUrl}${sep}maxWidth=$effectiveMaxPx&quality=$effectiveQuality"
            } else {
                imageUrl
            }
        }
        val request = remember(sizedUrl, effectiveMaxPx) {
            ImageRequest.Builder(context)
                .data(sizedUrl)
                .size(Size(effectiveMaxPx, effectiveMaxPx))
                .precision(Precision.INEXACT)
                .bitmapConfig(Bitmap.Config.ARGB_8888)
                .crossfade(false)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            colorFilter = colorFilter,
            modifier = modifier
        )
    }
}
