package com.switchlanez08.lunarmusic

import android.content.Context
import androidx.core.content.edit
import com.switchlanez08.lunarmusic.ui.screens.nowplaying.LyricLine
import com.switchlanez08.lunarmusic.ui.screens.nowplaying.parseEnhancedLrcWords
import com.switchlanez08.lunarmusic.ui.screens.nowplaying.parseLrc
import com.switchlanez08.lunarmusic.ui.screens.nowplaying.parseTtml
import kotlinx.coroutines.CoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.pow
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.get
import org.jellyfin.sdk.api.operations.AuthenticationApi
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder

enum class ReleaseCategory {
    ALBUM,
    MIXTAPE,
    SINGLE_EP,
    COMPILATION_SOUNDTRACK
}

data class JellyfinHomeGenreItem(
    val id: UUID,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val isPlaylist: Boolean,
    val isExplicit: Boolean = false,
    val songCount: Int = 0
)

data class JellyfinDecadeSection(
    val decadeLabel: String,
    val albums: List<JellyfinAlbum>
)

data class JellyfinHomeGenreSection(
    val genreName: String,
    val items: List<JellyfinHomeGenreItem>
)

data class JellyfinHomeEssentialGenreSection(
    val genreName: String,
    val albums: List<JellyfinAlbum>
)

data class JellyfinMoreLikeSection(
    val seedAlbum: JellyfinAlbum,
    val similarAlbums: List<JellyfinAlbum>
)

data class JellyfinAlbum(
    val id: UUID,
    val title: String,
    val artist: String,
    val imageUrl: String?,
    val isFavorite: Boolean = false,
    val isEssential: Boolean = false,
    val isExplicit: Boolean = false,
    val overview: String = "",
    val releaseCategory: ReleaseCategory = ReleaseCategory.ALBUM
)

data class JellyfinTrack(
    val id: UUID,
    val discNumber: Int = 1,
    val trackNumber: Int,
    val title: String,
    val artist: String,
    val isLossless: Boolean,
    val losslessLabel: String? = null,
    val isExplicit: Boolean = false,
    val isPopular: Boolean = false
)

data class JellyfinAlbumDetail(
    val id: UUID,
    val title: String,
    val artistName: String,
    val artistId: UUID?,
    val genreAndYear: String,
    val isLossless: Boolean,
    val losslessLabel: String? = null,
    val isExplicit: Boolean = false,
    val isFavorite: Boolean = false,
    val isEssential: Boolean = false,
    val description: String,
    val imageUrl: String?,
    val releaseDateText: String? = null,
    val summaryText: String = "",
    val copyrightText: String? = null,
    val tracks: List<JellyfinTrack>,
    val musicVideos: List<JellyfinMusicVideo> = emptyList(),
    val moreByArtist: List<JellyfinAlbum> = emptyList()
)

data class JellyfinPlaylist(
    val id: UUID,
    val title: String,
    val songCount: Int,
    val imageUrl: String?
)

data class JellyfinPlaylistDetail(
    val id: UUID,
    val title: String,
    val imageUrl: String?,
    val summaryText: String,
    val lastUpdatedText: String = "Just Updated",
    val overview: String = "",
    val isFavorite: Boolean = false,
    val tracks: List<PlayingTrack>
)

data class PlayingTrack(
    val id: UUID,
    val title: String,
    val artist: String,
    val albumTitle: String,
    val albumId: UUID? = null,
    val discNumber: Int = 1,
    val trackNumber: Int = 1,
    val imageUrl: String?,
    val isLossless: Boolean = false,
    val losslessLabel: String? = null,
    val audioDetails: String? = null,
    val isExplicit: Boolean = false,
    val isVideo: Boolean = false
)

data class JellyfinGenreCard(
    val id: UUID,
    val name: String,
    val imageUrl: String?
)

data class JellyfinGenreDetail(
    val genreName: String,
    val featuredBanners: List<JellyfinNewBannerItem>,
    val playlists: List<JellyfinNewBannerItem>,
    val newReleases: List<JellyfinAlbum>,
    val essentialAlbums: List<JellyfinAlbum>,
    val artists: List<JellyfinArtist>,
    val artistPlaylists: List<JellyfinNewBannerItem>,
    val musicVideos: List<JellyfinMusicVideo>,
    val hitsByDecade: List<JellyfinNewBannerItem>,
    val hitsByYear: List<JellyfinNewBannerItem>
)

data class JellyfinSearchResults(
    val albums: List<JellyfinAlbum>,
    val songs: List<PlayingTrack>,
    val playlists: List<JellyfinPlaylist>,
    val artists: List<JellyfinArtist> = emptyList()
)

data class JellyfinArtist(
    val id: UUID,
    val name: String,
    val imageUrl: String?
)

data class JellyfinArtistSong(
    val id: UUID,
    val title: String,
    val artist: String,
    val albumTitle: String,
    val albumAndYear: String,
    val imageUrl: String?,
    val isLossless: Boolean,
    val losslessLabel: String? = null,
    val isExplicit: Boolean = false
)

data class JellyfinMusicVideo(
    val id: UUID,
    val title: String,
    val artist: String = "",
    val year: String,
    val imageUrl: String?,
    val isExplicit: Boolean = false
)

data class JellyfinArtistDetail(
    val id: UUID,
    val name: String,
    val heroImageUrl: String?,
    val logoImageUrl: String? = null,
    val bio: String,
    val genres: List<String>,
    val originLocation: String? = null,
    val birthDateText: String? = null,
    val isFavorite: Boolean = false,
    val topSongs: List<JellyfinArtistSong>,
    val albums: List<JellyfinAlbum>,
    val appearsOnAlbums: List<JellyfinAlbum> = emptyList(),
    val musicVideos: List<JellyfinMusicVideo> = emptyList(),
    val artistPlaylists: List<JellyfinPlaylist> = emptyList(),
    val similarArtists: List<JellyfinArtist> = emptyList()
)

data class JellyfinNewBannerItem(
    val id: UUID,
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val caption: String,
    val bannerUrl: String?,
    val squareCoverUrl: String?,
    val isPlaylist: Boolean,
    val songCount: Int = 0
)

data class JellyfinNewTabContent(
    val banners: List<JellyfinNewBannerItem>,
    val bestNewSongs: List<PlayingTrack>,
    val newThisWeek: List<JellyfinAlbum>,
    val updatedPlaylists: List<JellyfinNewBannerItem> = emptyList(),
    val newMusicVideos: List<JellyfinMusicVideo> = emptyList()
)

data class JellyfinHomeTopPick(
    val id: UUID,
    val title: String,
    val subtitle: String,
    val overview: String,
    val imageUrl: String?,
    val songCount: Int,
    val isFirst: Boolean

)

object JellyfinManager {
    private var jellyfin: Jellyfin? = null
    val appScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    private val playlistSyncLocks = java.util.concurrent.ConcurrentHashMap<UUID, kotlinx.coroutines.sync.Mutex>()

    private fun lockForPlaylist(playlistId: UUID): kotlinx.coroutines.sync.Mutex =
        playlistSyncLocks.computeIfAbsent(playlistId) { kotlinx.coroutines.sync.Mutex() }
    private val favoriteTrackIds: MutableSet<UUID> =
        java.util.Collections.synchronizedSet(mutableSetOf<UUID>())
    private val pendingFavoriteWrites: MutableSet<UUID> =
        java.util.concurrent.ConcurrentHashMap.newKeySet<UUID>()

    // Remembers when you last successfully changed a favourite, so a stale
    // server answer can't undo it right after
    private val recentFavoriteWrites = java.util.concurrent.ConcurrentHashMap<UUID, Long>()
    private const val FAV_TRUST_MS = 30 * 1000L

    // Screens read this so they redraw whenever a favourite changes
    var favoriteVersion by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    // Screens read this so they redraw whenever an album's Essential tag changes
    var essentialVersion by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    fun isAlbumEssentialOverride(albumId: UUID, defaultEssential: Boolean): Boolean {
        val override = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString("album_essential_override_$albumId", null)
        return when (override) {
            "true" -> true
            "false" -> false
            else -> defaultEssential
        }
    }

    private fun setLocalFavorite(itemId: UUID, isFav: Boolean) {
        if (isFav) favoriteTrackIds.add(itemId) else favoriteTrackIds.remove(itemId)
        favoriteVersion++
    }
    private val blockedCuratorPrefix by lazy {
        String(android.util.Base64.decode("QXBwbGUgTXVzaWM=", android.util.Base64.DEFAULT))
    }


    private const val PREFS_NAME = "jellyfin_auth_prefs"
    private const val KEY_SERVER_URL = "server_url"
    private const val KEY_FALLBACK_URL = "fallback_server_url"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_USER_ID = "user_id"
    private var appContext: Context? = null

    var api: ApiClient? = null
        private set
    var userId: UUID? = null
        private set

    fun getPrimaryServerUrl(): String =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(KEY_SERVER_URL, "") ?: ""

    fun getFallbackServerUrl(): String =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(KEY_FALLBACK_URL, "") ?: ""

    fun setFallbackServerUrl(url: String) {
        val clean = normalizeUrl(url)
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
            putString(KEY_FALLBACK_URL, clean)
        }
    }

    private fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().removeSuffix("/")
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    fun isCurrentServerReachable(timeoutMs: Int = 2000): Boolean {
        val baseUrl = api?.baseUrl?.trimEnd('/') ?: return false
        return isServerReachable(baseUrl, timeoutMs)
    }

    private fun isServerReachable(baseUrl: String, timeoutMs: Int = 2500): Boolean {
        if (baseUrl.isBlank()) return false
        return runCatching {
            val conn = (java.net.URL("$baseUrl/System/Info/Public").openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        }.getOrDefault(false)
    }

    suspend fun resolveDirectRadioUrl(itemId: UUID): String? =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext null
            val token = currentApi.accessToken ?: return@withContext null

            // 1. Query /Items/{id}/PlaybackInfo (works for Jellyfin Live TV M3U channels)
            val playbackInfoUrl = runCatching {
                val endpoint = "$baseUrl/Items/$itemId/PlaybackInfo?UserId=$currentUserId"
                val conn = (java.net.URL(endpoint).openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", "MediaBrowser Token=\"$token\"")
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    doOutput = true
                }
                conn.outputStream.use { os ->
                    os.write("""{"UserId":"$currentUserId","AutoOpenLiveStream":false}""".toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                val body = if (code in 200..299) {
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } else null
                conn.disconnect()

                if (!body.isNullOrBlank()) {
                    val sources = org.json.JSONObject(body).optJSONArray("MediaSources")
                    var found: String? = null
                    if (sources != null) {
                        for (i in 0 until sources.length()) {
                            val path = sources.optJSONObject(i)?.optString("Path")?.trim().orEmpty()
                            if (path.startsWith("http://", ignoreCase = true) ||
                                path.startsWith("https://", ignoreCase = true)
                            ) {
                                found = path
                                break
                            }
                        }
                    }
                    found
                } else null
            }.getOrNull()

            // 2. Fallback to /Users/{id}/Items if PlaybackInfo didn't return an external Path
            val rawUrl = playbackInfoUrl ?: runCatching {
                val res = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "Ids" to itemId.toString(),
                        "Fields" to "MediaSources,Path"
                    )
                ).content
                val item = res.items.firstOrNull()
                listOfNotNull(item?.mediaSources?.firstOrNull()?.path, item?.path)
                    .firstOrNull {
                        it.startsWith("http://", ignoreCase = true) ||
                                it.startsWith("https://", ignoreCase = true)
                    }
            }.getOrNull()

            // 3. For Triton Digital (streamtheworld.com), _SC enables Shoutcast ICY song metadata
            val icyReadyUrl = rawUrl?.let { url ->
                if (url.contains("://streamtheworld.com", ignoreCase = true) &&
                    !url.contains("_SC", ignoreCase = true)
                ) {
                    url.replace(Regex("""\.(mp3|aac)(\?.*)?$""", RegexOption.IGNORE_CASE)) { m ->
                        "_SC${m.groupValues[0]}"
                    }
                } else {
                    url
                }
            }

            icyReadyUrl ?: "$baseUrl/Audio/$itemId/stream?static=true&api_key=$token"
        }

    fun getRadioStreamUrl(itemId: UUID): String? {
        val currentApi = api ?: return null
        val token = currentApi.accessToken ?: return null
        return "${currentApi.baseUrl}/Audio/$itemId/stream?static=true&api_key=$token"
    }

    fun getRemoteSessionCredentials(): Triple<String, String, String>? {
        val currentApi = api ?: return null
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return null
        val token = currentApi.accessToken ?: return null
        val uid = userId?.toString() ?: return null
        return Triple(baseUrl, token, uid)
    }

    fun getDirectStreamUrl(itemId: UUID): String? {
        val currentApi = api ?: return null
        val token = currentApi.accessToken ?: return null
        val targetBitrate = AppSettingsManager.resolveActiveStreamBitrate(appContext)
        val deviceId = currentApi.deviceInfo.id

        return if (targetBitrate == null) {
            "${currentApi.baseUrl}/Audio/$itemId/stream?static=true&DeviceId=$deviceId&api_key=$token"
        } else {
            val sessionId = UUID.randomUUID().toString().replace("-", "")
            "${currentApi.baseUrl}/Audio/$itemId/universal" +
                    "?UserId=$userId" +
                    "&DeviceId=$deviceId" +
                    "&PlaySessionId=$sessionId" +
                    "&Container=mp3" +
                    "&AudioCodec=mp3" +
                    "&AudioBitRate=$targetBitrate" +
                    "&MaxStreamingBitrate=$targetBitrate" +
                    "&TranscodingContainer=mp3" +
                    "&TranscodingProtocol=http" +
                    "&api_key=$token"
        }
    }

    fun getDownloadStreamUrl(itemId: UUID): String? {
        val currentApi = api ?: return null
        val token = currentApi.accessToken ?: return null
        val targetBitrate = AppSettingsManager.resolveDownloadBitrate()
        val deviceId = currentApi.deviceInfo.id

        return if (targetBitrate == null) {
            "${currentApi.baseUrl}/Audio/$itemId/stream?static=true&DeviceId=$deviceId&api_key=$token"
        } else {
            val sessionId = UUID.randomUUID().toString().replace("-", "")
            "${currentApi.baseUrl}/Audio/$itemId/stream" +
                    "?UserId=$userId" +
                    "&DeviceId=$deviceId" +
                    "&PlaySessionId=$sessionId" +
                    "&Container=mp3" +
                    "&AudioCodec=mp3" +
                    "&AudioBitRate=$targetBitrate" +
                    "&MaxStreamingBitrate=$targetBitrate" +
                    "&TranscodingContainer=mp3" +
                    "&TranscodingProtocol=http" +
                    "&api_key=$token"
        }
    }

    private val normalizationCache = java.util.concurrent.ConcurrentHashMap<UUID, Float>()
    private const val NORM_PREFS_NAME = "jellyfin_normalization_cache"

    private fun loadPersistedNormalizations(context: Context) {
        if (normalizationCache.isNotEmpty()) return
        runCatching {
            val prefs = context.getSharedPreferences(NORM_PREFS_NAME, Context.MODE_PRIVATE)
            for ((k, v) in prefs.all) {
                val uuid = runCatching { UUID.fromString(k) }.getOrNull() ?: continue
                val mult = (v as? Float) ?: continue
                normalizationCache[uuid] = mult
            }
        }
    }

    private fun saveNormalizationToDisk(itemId: UUID, multiplier: Float) {
        appContext?.getSharedPreferences(NORM_PREFS_NAME, Context.MODE_PRIVATE)?.edit {
            putFloat(itemId.toString(), multiplier)
        }
    }

    private val audioDetailsCache = java.util.concurrent.ConcurrentHashMap<UUID, Pair<String?, String>>()
    private const val AUDIO_DETAILS_PREFS = "jellyfin_audio_details_cache"

    private fun readPersistedAudioDetails(itemId: UUID): Pair<String?, String>? {
        val raw = appContext?.getSharedPreferences(AUDIO_DETAILS_PREFS, Context.MODE_PRIVATE)
            ?.getString(itemId.toString(), null) ?: return null
        val sep = raw.indexOf('|')
        if (sep < 0) return null
        val label = raw.substring(0, sep).takeIf { it.isNotEmpty() }
        val details = raw.substring(sep + 1)
        if (details.isEmpty()) return null
        return (label to details).also { audioDetailsCache[itemId] = it }
    }

    private fun savePersistedAudioDetails(itemId: UUID, pair: Pair<String?, String>) {
        appContext?.getSharedPreferences(AUDIO_DETAILS_PREFS, Context.MODE_PRIVATE)?.edit {
            putString(itemId.toString(), "${pair.first.orEmpty()}|${pair.second}")
        }
    }

    suspend fun getTrackAudioDetails(itemId: UUID): Pair<String?, String>? =
        withContext(Dispatchers.IO) {
            audioDetailsCache[itemId]?.let { return@withContext it }
            readPersistedAudioDetails(itemId)?.let { return@withContext it }
            DownloadManager.getOfflineTrack(itemId)?.let { offline ->
                val details = offline.audioDetails
                if (!details.isNullOrBlank()) {
                    val pair = offline.losslessLabel to details
                    audioDetailsCache[itemId] = pair
                    return@withContext pair
                }
            }

            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null

            runCatching {
                val res = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "Ids" to itemId.toString(),
                        "Fields" to "MediaSources"
                    )
                ).content

                val item = res.items.firstOrNull() ?: return@runCatching null
                val source = item.mediaSources?.firstOrNull() ?: return@runCatching null
                val audioStream = source.mediaStreams?.firstOrNull {
                    it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                } ?: return@runCatching null

                val effectiveBitRate = audioStream.bitRate ?: source.bitrate
                val (isLossless, qualityLabel) = formatAudioQuality(
                    container = source.container,
                    codec = audioStream.codec,
                    profile = audioStream.profile,
                    channelLayout = audioStream.channelLayout,
                    channels = audioStream.channels,
                    bitDepth = audioStream.bitDepth,
                    sampleRate = audioStream.sampleRate,
                    bitRate = effectiveBitRate
                )

                val bitDepth = audioStream.bitDepth
                val sampleRate = audioStream.sampleRate
                val kbps = (effectiveBitRate ?: 0) / 1000
                val codecUpper = (audioStream.codec ?: source.container ?: "").uppercase()

                val khzText = sampleRate?.let { sr ->
                    val khz = sr / 1000.0
                    if (sr % 1000 == 0) "${sr / 1000} kHz"
                    else String.format(java.util.Locale.US, "%.1f kHz", khz)
                }

                val specPrefix = listOfNotNull(
                    bitDepth?.let { "$it-bit" },
                    khzText
                ).joinToString("/")

                val details = when {
                    qualityLabel == "Dolby Atmos" ->
                        listOfNotNull(specPrefix.takeIf { it.isNotEmpty() }, "Dolby Atmos").joinToString(" ")
                    isLossless && specPrefix.isNotEmpty() ->
                        listOfNotNull(specPrefix, codecUpper.takeIf { it.isNotEmpty() }, qualityLabel ?: "Lossless").joinToString(" ")
                    isLossless ->
                        listOfNotNull(codecUpper.takeIf { it.isNotEmpty() }, qualityLabel ?: "Lossless").joinToString(" ")
                    kbps > 0 && codecUpper.isNotEmpty() ->
                        "$kbps kbps $codecUpper"
                    specPrefix.isNotEmpty() && codecUpper.isNotEmpty() ->
                        "$specPrefix $codecUpper"
                    codecUpper.isNotEmpty() ->
                        codecUpper
                    else ->
                        qualityLabel ?: "Audio"
                }

                val pair = qualityLabel to details
                audioDetailsCache[itemId] = pair
                savePersistedAudioDetails(itemId, pair)
                pair
            }.getOrNull()
        }

    suspend fun fetchAllTrackSmartMetadata(): Map<String, SmartPlaylistEvaluator.TrackRemoteMeta> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyMap()
            val currentUserId = userId ?: return@withContext emptyMap()
            runCatching {
                val out = HashMap<String, SmartPlaylistEvaluator.TrackRemoteMeta>(2048)
                var startIndex = 0
                val pageSize = 10000

                data class AlbumMetaFallback(
                    val year: Int?,
                    val premiereEpoch: Long,
                    val genresText: String,
                    val tags: List<String>
                )

                // Also fetch album years/premiere dates/genres/tags as fallback for tracks
                val albumsDeferred = async { runCatching {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                            "Recursive" to "true",
                            "Fields" to "Genres,Tags,PremiereDate",
                            "EnableImages" to "false",
                            "EnableTotalRecordCount" to "false",
                            "Limit" to "10000"
                        )
                    ).content.items.associate { alb ->
                        val albPremiere = alb.premiereDate
                            ?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                        alb.id.toString().lowercase() to AlbumMetaFallback(
                            year = alb.productionYear,
                            premiereEpoch = albPremiere,
                            genresText = resolveItemGenres(alb).joinToString(", "),
                            tags = alb.tags.orEmpty()
                        )
                    }
                }.getOrDefault(emptyMap()) }

                val albumMetaById = albumsDeferred.await()

                while (true) {
                    val res = currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                            "Recursive" to "true",
                            "EnableUserData" to "true",
                            "Fields" to "Genres,Tags,DateCreated,PremiereDate,UserData",
                            "EnableImages" to "false",
                            "StartIndex" to startIndex.toString(),
                            "Limit" to pageSize.toString(),
                            "EnableTotalRecordCount" to "false"
                        )
                    ).content

                    for (item in res.items) {
                        val albFallback = item.albumId?.toString()?.lowercase()?.let { albumMetaById[it] }
                        val resolvedYear = item.productionYear ?: albFallback?.year
                        val itemPremiere = item.premiereDate
                            ?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                        val resolvedPremiere = if (itemPremiere > 0L) itemPremiere else (albFallback?.premiereEpoch ?: 0L)
                        val trackGenres = resolveItemGenres(item).joinToString(", ")
                        val resolvedGenres = trackGenres.ifBlank { albFallback?.genresText.orEmpty() }
                        val inheritedAlbumTags = albFallback?.tags.orEmpty().filterNot { tag ->
                            val t = tag.trim()
                            t.equals("Popular", ignoreCase = true) ||
                                    t.startsWith("TopTracks:", ignoreCase = true) ||
                                    t.startsWith("TopTracks=", ignoreCase = true)
                        }
                        val mergedTags = (item.tags.orEmpty() + inheritedAlbumTags).distinct()
                        val isFav = item.userData?.isFavorite == true
                        val playCount = item.userData?.playCount ?: 0
                        val lastPlayedEpoch = item.userData?.lastPlayedDate
                            ?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                        val dateCreatedEpoch = item.dateCreated
                            ?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L

                        out[item.id.toString().lowercase()] = SmartPlaylistEvaluator.TrackRemoteMeta(
                            year = resolvedYear,
                            premiereDateEpoch = resolvedPremiere,
                            genresText = resolvedGenres,
                            isFavorite = isFav,
                            tags = mergedTags,
                            playCount = playCount,
                            lastPlayedEpoch = lastPlayedEpoch,
                            dateCreatedEpoch = dateCreatedEpoch,
                            durationTicks = item.runTimeTicks ?: 0L
                        )
                    }

                    if (res.items.size < pageSize) {
                        break
                    }
                    startIndex += res.items.size
                }
                out
            }.getOrDefault(emptyMap())
        }

    suspend fun createOrUpdateUserPlaylist(
        context: Context,
        existingId: UUID? = null,
        name: String,
        description: String,
        tags: List<String>,
        coverUri: android.net.Uri?,
        coverUrl: String?,
        smartConfig: SmartPlaylistConfig?,
        autoDownload: Boolean = false
    ): JellyfinPlaylist? = withContext(Dispatchers.IO) {
        val currentApi = api ?: return@withContext null
        val currentUserId = userId ?: return@withContext null
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext null
        val token = currentApi.accessToken ?: return@withContext null

        runCatching {
            val matchedTracks = if (smartConfig != null) {
                SmartPlaylistEvaluator.evaluateLocalTracks(smartConfig)
            } else {
                emptyList()
            }

            // 1. Create user-scoped playlist (private to currentUserId on Jellyfin)
            val playlistId: UUID = if (existingId != null) {
                existingId
            } else {
                val initialTrackIds = matchedTracks.take(100).map { it.id }
                val createBody = org.json.JSONObject().apply {
                    put("Name", name)
                    put("UserId", currentUserId.toString())
                    put("MediaType", "Audio")
                    put("IsPublic", false)
                    if (initialTrackIds.isNotEmpty()) {
                        put("Ids", org.json.JSONArray(initialTrackIds))
                    }
                }.toString()

                val createBytes = createBody.toByteArray(Charsets.UTF_8)
                val conn = (java.net.URL("$baseUrl/Playlists").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    val authHeader = buildMediaBrowserAuthHeader(token)
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    setFixedLengthStreamingMode(createBytes.size)
                    doOutput = true
                }
                conn.outputStream.use { it.write(createBytes) }
                val code = conn.responseCode
                val respBody = if (code in 200..299) {
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } else {
                    val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    android.util.Log.e("JellyfinManager", "Create playlist failed HTTP $code: $err")
                    null
                }
                conn.disconnect()
                if (respBody.isNullOrBlank()) return@withContext null
                val rawId = org.json.JSONObject(respBody).optString("Id").trim()
                val dashedId = if (rawId.length == 32 && !rawId.contains("-")) {
                    "${rawId.substring(0, 8)}-${rawId.substring(8, 12)}-${rawId.substring(12, 16)}-${rawId.substring(16, 20)}-${rawId.substring(20)}"
                } else {
                    rawId
                }
                UUID.fromString(dashedId)
            }

            // Read image bytes while the contentResolver URI permission is still active
            val rawImageBytes: ByteArray? = when {
                coverUri != null -> {
                    context.contentResolver.openInputStream(coverUri)?.use { it.readBytes() }
                }
                !coverUrl.isNullOrBlank() -> {
                    var currentUrl = coverUrl
                    var downloaded: ByteArray? = null
                    repeat(4) {
                        if (downloaded != null) return@repeat
                        val dlConn = (java.net.URL(currentUrl).openConnection() as java.net.HttpURLConnection).apply {
                            instanceFollowRedirects = true
                            requestMethod = "GET"
                            setRequestProperty("User-Agent", "LunarMusic/1.3.1")
                            connectTimeout = 8000
                            readTimeout = 8000
                        }
                        val code = dlConn.responseCode
                        if (code in 300..399) {
                            val loc = dlConn.getHeaderField("Location")
                            dlConn.disconnect()
                            if (!loc.isNullOrBlank()) {
                                currentUrl = java.net.URL(java.net.URL(currentUrl), loc).toString()
                            }
                        } else {
                            if (code in 200..299) {
                                downloaded = dlConn.inputStream.use { it.readBytes() }
                            }
                            dlConn.disconnect()
                        }
                    }
                    downloaded
                }
                else -> null
            }

            // Save a uniquely named local cover file so Coil never serves a stale file:// cache entry
            val localCoverFile = if (rawImageBytes != null && rawImageBytes.isNotEmpty()) {
                runCatching {
                    val dir = java.io.File(context.applicationContext.filesDir, "playlist_covers").apply { mkdirs() }
                    dir.listFiles { f -> f.name.startsWith("$playlistId") }?.forEach { it.delete() }
                    val file = java.io.File(dir, "${playlistId}_${System.currentTimeMillis()}.jpg")
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(rawImageBytes, 0, rawImageBytes.size)
                    if (bmp != null) {
                        file.outputStream().use { out -> bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out) }
                        bmp.recycle()
                    } else {
                        file.writeBytes(rawImageBytes)
                    }
                    file
                }.getOrNull()
            } else null

            val immediateImageUrl = localCoverFile?.let { android.net.Uri.fromFile(it).toString() }
                ?: localCoverUrl(playlistId)
                ?: "$baseUrl/Items/$playlistId/Images/Primary?api_key=$token&tag=${System.currentTimeMillis()}"

            saveLocalPlaylistConfig(playlistId, description, tags, smartConfig, autoDownload)

            val immediateTracks = if (smartConfig != null) {
                matchedTracks.mapNotNull { entity ->
                    runCatching {
                        PlayingTrack(
                            id = UUID.fromString(entity.id),
                            title = entity.title,
                            artist = entity.artist,
                            albumTitle = entity.albumTitle,
                            albumId = entity.albumId.takeIf { it.isNotBlank() }?.let { UUID.fromString(it) },
                            discNumber = entity.discNumber,
                            trackNumber = entity.trackNumber,
                            imageUrl = entity.imageUrl,
                            isLossless = entity.isLossless,
                            losslessLabel = entity.losslessLabel,
                            isExplicit = entity.isExplicit
                        )
                    }.getOrNull()
                }
            } else if (existingId != null) {
                getPlaylistDetails(existingId, forceNetwork = false)?.tracks.orEmpty()
            } else {
                emptyList()
            }

            if (autoDownload && immediateTracks.isNotEmpty()) {
                DownloadManager.init(context.applicationContext)
                DownloadManager.enqueueTracks(immediateTracks)
            }

            val existingFav = existingId?.let { getPlaylistDetails(it, forceNetwork = false)?.isFavorite } ?: false
            val immediateDetail = JellyfinPlaylistDetail(
                id = playlistId,
                title = name,
                imageUrl = immediateImageUrl,
                summaryText = "${immediateTracks.size} ${if (immediateTracks.size == 1) "song" else "songs"}",
                lastUpdatedText = "Just Updated",
                overview = SmartPlaylistSerializer.stripMetadata(description),
                isFavorite = existingFav,
                tracks = immediateTracks
            )
            LocalSnapshotCache.write("playlist_detail_v3_$playlistId", immediateDetail)

            appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.edit {
                    putLong("playlist_updated_$playlistId", System.currentTimeMillis())
                    putInt("smart_pl_sync_ver_$playlistId", LibrarySyncManager.syncVersion)
                }

            val resultPlaylist = JellyfinPlaylist(
                id = playlistId,
                title = name,
                songCount = immediateTracks.size,
                imageUrl = immediateImageUrl
            )
            if (LibrarySyncManager.isReady()) {
                val dao = LibrarySyncManager.dao()
                val newEntity = PlaylistEntity(
                    id = playlistId.toString(),
                    title = name,
                    songCount = immediateTracks.size,
                    imageUrl = immediateImageUrl
                )
                if (dao.getAllPlaylistsOnce().isNotEmpty()) {
                    dao.upsertPlaylists(listOf(newEntity))
                } else {
                    val others = getPlaylists(forceNetwork = false)
                    dao.upsertPlaylists(
                        (others.filterNot { it.id == playlistId }.map {
                            PlaylistEntity(
                                id = it.id.toString(),
                                title = it.title,
                                songCount = it.songCount,
                                imageUrl = it.imageUrl
                            )
                        } + newEntity)
                    )
                }
                LibrarySyncManager.notifyPlaylistsChanged()
            }

            if (tags.any { it.equals("TPFY", true) }) LocalSnapshotCache.invalidate("home_top_picks")
            if (tags.any { it.equals("MOOD", true) }) LocalSnapshotCache.invalidate("home_mood_playlists")
            if (tags.any { it.equals("SARS", true) }) LocalSnapshotCache.invalidate("home_new_releases_release_date_20")
            extractTagGenres(tags).forEach { g ->
                LocalSnapshotCache.invalidate("genre_detail_v8_${g.lowercase().trim()}")
            }

            // Finish server metadata, remaining track sync (>100), and cover upload in appScope
            appScope.launch {
                lockForPlaylist(playlistId).withLock {
                    val fullOverview = SmartPlaylistSerializer.attachMetadata(description, smartConfig)
                val getConn = (java.net.URL("$baseUrl/Items/$playlistId?userId=$currentUserId").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", buildMediaBrowserAuthHeader(token))
                    setRequestProperty("Accept", "application/json")
                }
                val itemJson = if (getConn.responseCode in 200..299) {
                    org.json.JSONObject(getConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                } else null
                getConn.disconnect()

                if (itemJson != null) {
                    val existingTagsArr = itemJson.optJSONArray("Tags") ?: org.json.JSONArray()
                    val keptTags = mutableListOf<String>()
                    for (i in 0 until existingTagsArr.length()) {
                        val t = existingTagsArr.optString(i)
                        val isManagedTag = t.equals("TPFY", true) ||
                                t.equals("MOOD", true) ||
                                t.equals("SARS", true) ||
                                t.startsWith("ARTIST:", true) ||
                                t.startsWith("ARTIST=", true) ||
                                t.startsWith("GENRE:", true) ||
                                t.startsWith("GENRE=", true)
                        if (t.isNotBlank() && !isManagedTag) {
                            keptTags.add(t)
                        }
                    }
                    val mergedTags = (keptTags + tags).distinct()
                    itemJson.put("Name", name)
                    itemJson.put("Overview", fullOverview)
                    itemJson.put("Tags", org.json.JSONArray(mergedTags))

                    val updateBytes = itemJson.toString().toByteArray(Charsets.UTF_8)
                    val updateConn = (java.net.URL("$baseUrl/Items/$playlistId").openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 8000
                        readTimeout = 8000
                        val authHeader = buildMediaBrowserAuthHeader(token)
                        setRequestProperty("X-Emby-Token", token)
                        setRequestProperty("Authorization", authHeader)
                        setRequestProperty("Content-Type", "application/json")
                        setFixedLengthStreamingMode(updateBytes.size)
                        doOutput = true
                    }
                    updateConn.outputStream.use { it.write(updateBytes) }
                    updateConn.responseCode
                    updateConn.disconnect()
                }

                if (smartConfig != null && (existingId != null || matchedTracks.size > 100)) {
                    syncPlaylistItemsOnServer(playlistId, matchedTracks.map { it.id })
                }

                if (localCoverFile != null && localCoverFile.exists()) {
                    val jpegBytes = localCoverFile.readBytes()
                    val base64Bytes = android.util.Base64.encodeToString(jpegBytes, android.util.Base64.NO_WRAP)
                        .toByteArray(Charsets.UTF_8)
                    val imgConn = (java.net.URL("$baseUrl/Items/$playlistId/Images/Primary").openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 8000
                        readTimeout = 8000
                        val authHeader = buildMediaBrowserAuthHeader(token)
                        setRequestProperty("X-Emby-Token", token)
                        setRequestProperty("Authorization", authHeader)
                        setRequestProperty("Content-Type", "image/jpeg")
                        setRequestProperty("Accept", "*/*")
                        setFixedLengthStreamingMode(base64Bytes.size)
                        doOutput = true
                    }
                    imgConn.outputStream.use { it.write(base64Bytes) }
                    val imgCode = imgConn.responseCode
                    if (imgCode !in 200..299) {
                        android.util.Log.e("JellyfinManager", "Cover upload failed HTTP $imgCode")
                    }
                    imgConn.disconnect()
                }

                    val immediateDetail = JellyfinPlaylistDetail(
                        id = playlistId,
                        title = name,
                        imageUrl = immediateImageUrl,
                        summaryText = "${immediateTracks.size} ${if (immediateTracks.size == 1) "song" else "songs"}",
                        lastUpdatedText = "Just Updated",
                        overview = SmartPlaylistSerializer.stripMetadata(description),
                        isFavorite = existingFav,
                        tracks = immediateTracks
                    )
                LocalSnapshotCache.write("playlist_detail_v3_$playlistId", immediateDetail)

                appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    ?.edit {
                        putLong("playlist_updated_$playlistId", System.currentTimeMillis())
                        putInt("smart_pl_sync_ver_$playlistId", LibrarySyncManager.syncVersion)
                    }

                val resultPlaylist = JellyfinPlaylist(
                    id = playlistId,
                    title = name,
                    songCount = immediateTracks.size,
                    imageUrl = immediateImageUrl
                )
                if (LibrarySyncManager.isReady()) {
                    val dao = LibrarySyncManager.dao()
                    val newEntity = PlaylistEntity(
                        id = playlistId.toString(),
                        title = name,
                        songCount = immediateTracks.size,
                        imageUrl = immediateImageUrl
                    )
                    if (dao.getAllPlaylistsOnce().isNotEmpty()) {
                        dao.upsertPlaylists(listOf(newEntity))
                    } else {
                        val others = getPlaylists(forceNetwork = true)
                        dao.upsertPlaylists(
                            (others.filterNot { it.id == playlistId }.map {
                                PlaylistEntity(
                                    id = it.id.toString(),
                                    title = it.title,
                                    songCount = it.songCount,
                                    imageUrl = it.imageUrl
                                )
                            } + newEntity)
                        )
                    }
                    LibrarySyncManager.notifyPlaylistsChanged()
                }

                    LocalSnapshotCache.write("playlist_detail_v3_$playlistId", immediateDetail)
                }
            }

            resultPlaylist
        }.onFailure { e ->
            android.util.Log.e("JellyfinManager", "createOrUpdateUserPlaylist failed", e)
        }.getOrNull()
    }

    fun isPlaylistAutoDownloadEnabled(playlistId: UUID): Boolean =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getBoolean("auto_download_pl_$playlistId", false) ?: false

    fun setPlaylistAutoDownloadEnabled(playlistId: UUID, enabled: Boolean) {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
            putBoolean("auto_download_pl_$playlistId", enabled)
        }
    }

    private fun saveLocalPlaylistConfig(
        playlistId: UUID,
        description: String,
        tags: List<String>,
        smartConfig: SmartPlaylistConfig?,
        autoDownload: Boolean? = null
    ) {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
            putString("smart_pl_desc_$playlistId", description)
            putStringSet("smart_pl_tags_$playlistId", tags.toSet())
            if (autoDownload != null) {
                putBoolean("auto_download_pl_$playlistId", autoDownload)
            }
            if (smartConfig != null) {
                putString("smart_pl_raw_overview_$playlistId", SmartPlaylistSerializer.attachMetadata(description, smartConfig))
            } else {
                remove("smart_pl_raw_overview_$playlistId")
            }
        }
    }

    private fun readLocalPlaylistConfig(playlistId: UUID): Triple<String, List<String>, SmartPlaylistConfig?>? {
        val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return null
        val raw = prefs.getString("smart_pl_raw_overview_$playlistId", null)
        val desc = prefs.getString("smart_pl_desc_$playlistId", null)
        val tags = prefs.getStringSet("smart_pl_tags_$playlistId", null)?.toList()
        if (raw == null && desc == null && tags == null) return null
        val config = SmartPlaylistSerializer.extractConfig(raw)
        val cleanDesc = desc ?: SmartPlaylistSerializer.stripMetadata(raw)
        return Triple(cleanDesc, tags.orEmpty(), config)
    }

    private suspend fun syncPlaylistItemsOnServer(playlistId: UUID, desiredTrackIds: List<String>): Boolean {
        val currentApi = api ?: return false
        val currentUserId = userId ?: return false
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return false
        val token = currentApi.accessToken ?: return false
        val authHeader = buildMediaBrowserAuthHeader(token)

        val currentItems = try {
            currentApi.get<BaseItemDtoQueryResult>(
                pathTemplate = "/Playlists/$playlistId/Items",
                queryParameters = mapOf("UserId" to currentUserId.toString())
            ).content.items
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (_: Throwable) {
            return false
        }

        val currentEntryIds = currentItems.mapNotNull { it.playlistItemId }
        for (chunk in currentEntryIds.chunked(100)) {
            val delOk = try {
                val delConn = (java.net.URL("$baseUrl/Playlists/$playlistId/Items?EntryIds=${chunk.joinToString(",")}").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "DELETE"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", authHeader)
                }
                val code = delConn.responseCode
                delConn.disconnect()
                code in 200..299
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Throwable) {
                false
            }
            if (!delOk) return false
        }

        for (chunk in desiredTrackIds.chunked(100)) {
            val addOk = try {
                val addConn = (java.net.URL("$baseUrl/Playlists/$playlistId/Items?Ids=${chunk.joinToString(",")}&UserId=$currentUserId").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", authHeader)
                    doOutput = true
                    setFixedLengthStreamingMode(0)
                }
                val code = addConn.responseCode
                addConn.disconnect()
                code in 200..299
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Throwable) {
                false
            }
            if (!addOk) return false
        }
        return true
    }

    suspend fun getPlaylistEditMetadata(playlistId: UUID): Triple<String, List<String>, SmartPlaylistConfig?>? =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext readLocalPlaylistConfig(playlistId)
            val currentUserId = userId ?: return@withContext readLocalPlaylistConfig(playlistId)
            val serverMeta = runCatching {
                val dto = currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                    pathTemplate = "/Items/$playlistId",
                    queryParameters = mapOf(
                        "userId" to currentUserId.toString(),
                        "Fields" to "Overview,Tags"
                    )
                ).content
                val rawOverview = dto.overview ?: ""
                val config = SmartPlaylistSerializer.extractConfig(rawOverview)
                val cleanDesc = SmartPlaylistSerializer.stripMetadata(rawOverview)
                Triple(cleanDesc, dto.tags.orEmpty(), config)
            }.getOrNull()

            val localFallback = readLocalPlaylistConfig(playlistId)
            when {
                serverMeta != null && serverMeta.third != null -> serverMeta
                localFallback != null -> Triple(
                    serverMeta?.first?.takeIf { it.isNotBlank() } ?: localFallback.first,
                    (serverMeta?.second.orEmpty() + localFallback.second).distinct(),
                    localFallback.third
                )
                else -> serverMeta
            }
        }

    suspend fun refreshSmartPlaylistTracksIfNeeded(playlistId: UUID): Boolean =
        appScope.async {
            lockForPlaylist(playlistId).withLock {
                val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val currentSyncVer = LibrarySyncManager.syncVersion * 10007 + DownloadManager.downloadedTracks.size
                val lastEvaluatedSyncVer = prefs?.getInt("smart_pl_sync_ver_$playlistId", -1) ?: -1
                if (lastEvaluatedSyncVer == currentSyncVer) return@withLock false

                val meta = getPlaylistEditMetadata(playlistId) ?: return@withLock false
                val config = meta.third ?: return@withLock false
                val matched = try {
                    SmartPlaylistEvaluator.evaluateLocalTracks(config)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    android.util.Log.e("JellyfinManager", "Smart refresh skipped", e)
                    return@withLock false
                }
                val synced = syncPlaylistItemsOnServer(playlistId, matched.map { it.id })
                if (!synced) return@withLock false

                if (isPlaylistAutoDownloadEnabled(playlistId)) {
                    appContext?.let { DownloadManager.init(it) }
                    val playableMatched = matched.mapNotNull { entity ->
                        runCatching {
                            PlayingTrack(
                                id = UUID.fromString(entity.id),
                                title = entity.title,
                                artist = entity.artist,
                                albumTitle = entity.albumTitle,
                                albumId = entity.albumId.takeIf { it.isNotBlank() }?.let { UUID.fromString(it) },
                                discNumber = entity.discNumber,
                                trackNumber = entity.trackNumber,
                                imageUrl = entity.imageUrl,
                                isLossless = entity.isLossless,
                                losslessLabel = entity.losslessLabel,
                                isExplicit = entity.isExplicit
                            )
                        }.getOrNull()
                    }
                    DownloadManager.enqueueTracks(playableMatched)
                }

                prefs?.edit { putInt("smart_pl_sync_ver_$playlistId", currentSyncVer) }
                LocalSnapshotCache.invalidate("playlist_detail_v3_$playlistId")
                true
            }
        }.await()

    suspend fun deletePlaylist(playlistId: UUID): Boolean =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext false
            val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext false
            val token = currentApi.accessToken ?: return@withContext false

            val deletedOnServer = runCatching {
                val conn = (java.net.URL("$baseUrl/Items/$playlistId").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "DELETE"
                    val authHeader = buildMediaBrowserAuthHeader(token)
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Accept", "*/*")
                }
                val code = conn.responseCode
                if (code !in 200..299 && code != 404) {
                    val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    android.util.Log.e("JellyfinManager", "deletePlaylist HTTP $code: $err")
                }
                conn.disconnect()
                code in 200..299 || code == 404
            }.getOrDefault(false)

            if (!deletedOnServer) return@withContext false

            // Remove from local Room database, snapshot cache, prefs, and local cover file
            if (LibrarySyncManager.isReady()) {
                val dao = LibrarySyncManager.dao()
                val remaining = dao.getAllPlaylistsOnce()
                    .filterNot { it.id.equals(playlistId.toString(), ignoreCase = true) }
                dao.clearAllPlaylists()
                if (remaining.isNotEmpty()) {
                    dao.upsertPlaylists(remaining)
                }
            }

            appContext?.let { ctx ->
                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
                    remove("playlist_updated_$playlistId")
                    remove("smart_pl_sync_ver_$playlistId")
                    remove("smart_pl_desc_$playlistId")
                    remove("smart_pl_tags_$playlistId")
                    remove("smart_pl_raw_overview_$playlistId")
                }
                runCatching {
                    val dir = java.io.File(ctx.filesDir, "playlist_covers")
                    dir.listFiles { f -> f.name.startsWith("$playlistId") }?.forEach { it.delete() }
                }
            }

            LocalSnapshotCache.invalidate("playlist_detail_v3_$playlistId")
            LocalSnapshotCache.invalidate("home_top_picks")
            LocalSnapshotCache.invalidate("home_mood_playlists")
            LocalSnapshotCache.invalidate("home_new_releases_release_date_20")
            LibrarySyncManager.notifyPlaylistsChanged()
            true
        }

    private suspend fun deleteItemOnServer(itemId: UUID): Boolean {
        val currentApi = api ?: return false
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return false
        val token = currentApi.accessToken ?: return false

        return runCatching {
            val conn = (java.net.URL("$baseUrl/Items/$itemId").openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "DELETE"
                val authHeader = buildMediaBrowserAuthHeader(token)
                setRequestProperty("X-Emby-Token", token)
                setRequestProperty("Authorization", authHeader)
                setRequestProperty("Accept", "*/*")
            }
            val code = conn.responseCode
            if (code !in 200..299 && code != 404) {
                val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                android.util.Log.e("JellyfinManager", "deleteItemOnServer($itemId) HTTP $code: $err")
            }
            conn.disconnect()
            code in 200..299 || code == 404
        }.getOrDefault(false)
    }

    suspend fun deleteSongFromLibrary(songId: UUID, albumId: UUID? = null): Boolean =
        withContext(Dispatchers.IO) {
            if (!deleteItemOnServer(songId)) return@withContext false

            DownloadManager.deleteDownload(songId)

            if (LibrarySyncManager.isReady()) {
                val dao = LibrarySyncManager.dao()
                val songIdStr = songId.toString()
                val remainingTracks = dao.getAllTracksOnce()
                    .filterNot { it.id.equals(songIdStr, ignoreCase = true) }
                dao.clearAllTracks()
                if (remainingTracks.isNotEmpty()) {
                    dao.upsertTracks(remainingTracks)
                }
                LibrarySyncManager.notifyPlaylistsChanged()
            }

            albumId?.let { LocalSnapshotCache.invalidate("album_detail_$it") }
            LocalSnapshotCache.invalidate("home_recently_played_v2_20")
            LocalSnapshotCache.invalidate("home_new_releases_release_date_20")
            SmartPlaylistEvaluator.clearCache()
            true
        }

    suspend fun deleteAlbumFromLibrary(albumId: UUID): Boolean =
        withContext(Dispatchers.IO) {
            val albumIdStr = albumId.toString()
            val cachedTrackIds = if (LibrarySyncManager.isReady()) {
                LibrarySyncManager.dao().getAllTracksOnce()
                    .filter { it.albumId.equals(albumIdStr, ignoreCase = true) }
                    .mapNotNull { runCatching { UUID.fromString(it.id) }.getOrNull() }
            } else {
                emptyList()
            }
            val detailTrackIds = getAlbumDetails(albumId, forceNetwork = false)?.tracks?.map { it.id }.orEmpty()
            val allAlbumTrackIds = (cachedTrackIds + detailTrackIds).distinct()

            if (!deleteItemOnServer(albumId)) return@withContext false

            if (allAlbumTrackIds.isNotEmpty()) {
                DownloadManager.deleteDownloads(allAlbumTrackIds)
            }

            if (LibrarySyncManager.isReady()) {
                val dao = LibrarySyncManager.dao()
                val trackIdSet = allAlbumTrackIds.map { it.toString().lowercase() }.toSet()

                val remainingTracks = dao.getAllTracksOnce()
                    .filterNot {
                        it.albumId.equals(albumIdStr, ignoreCase = true) ||
                                it.id.lowercase() in trackIdSet
                    }
                dao.clearAllTracks()
                if (remainingTracks.isNotEmpty()) {
                    dao.upsertTracks(remainingTracks)
                }

                val remainingAlbums = dao.getAllAlbumsOnce()
                    .filterNot { it.id.equals(albumIdStr, ignoreCase = true) }
                dao.clearAllAlbums()
                if (remainingAlbums.isNotEmpty()) {
                    dao.upsertAlbums(remainingAlbums)
                }

                LibrarySyncManager.notifyPlaylistsChanged()
            }

            LocalSnapshotCache.invalidate("album_detail_$albumId")
            LocalSnapshotCache.invalidate("home_recently_played_v2_20")
            LocalSnapshotCache.invalidate("home_new_releases_release_date_20")
            SmartPlaylistEvaluator.clearCache()
            true
        }

    fun getCachedNormalizationMultiplier(itemId: UUID): Float? = normalizationCache[itemId]

    suspend fun prefetchNormalizationMultipliers(itemIds: List<UUID>) =
        withContext(Dispatchers.IO) {
            val missing = itemIds.distinct().filter { !normalizationCache.containsKey(it) }.take(60)
            if (missing.isEmpty()) return@withContext
            val currentApi = api ?: return@withContext
            val currentUserId = userId ?: return@withContext

            runCatching {
                val res = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "Ids" to missing.joinToString(","),
                        "Fields" to "NormalizationGain"
                    )
                ).content

                val prefsEditor = appContext?.getSharedPreferences(NORM_PREFS_NAME, Context.MODE_PRIVATE)?.edit()
                for (dto in res.items) {
                    val gainDb = dto.normalizationGain
                    val mult = if (gainDb != null) {
                        10.0.pow(gainDb.toDouble() / 20.0).toFloat().coerceIn(0.25f, 1.0f)
                    } else {
                        1.0f
                    }
                    normalizationCache[dto.id] = mult
                    prefsEditor?.putFloat(dto.id.toString(), mult)
                }
                prefsEditor?.apply()
            }
        }

    /**
     * Fetches Jellyfin's ReplayGain / LUFS NormalizationGain (in dB) and converts it
     * to a linear ExoPlayer volume multiplier (0.25f..1.0f).
     */
    suspend fun getTrackNormalizationMultiplier(itemId: UUID): Float =
        withContext(Dispatchers.IO) {
            normalizationCache[itemId]?.let { return@withContext it }

            val currentApi = api ?: return@withContext 1.0f
            val currentUserId = userId ?: return@withContext 1.0f

            try {
                val res = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "Ids" to itemId.toString(),
                        "Fields" to "NormalizationGain"
                    )
                ).content

                val gainDb = res.items.firstOrNull()?.normalizationGain
                val multiplier = if (gainDb != null) {
                    10.0.pow(gainDb.toDouble() / 20.0)
                        .toFloat()
                        .coerceIn(0.25f, 1.0f)
                } else {
                    1.0f
                }
                normalizationCache[itemId] = multiplier
                saveNormalizationToDisk(itemId, multiplier)
                multiplier
            } catch (_: Throwable) {
                1.0f
            }
        }

    fun getMusicVideoStreamUrl(videoId: UUID): String? {
        val currentApi = api ?: return null
        val token = currentApi.accessToken ?: return null
        return "${currentApi.baseUrl}/Videos/$videoId/stream?static=true&api_key=$token"
    }

    suspend fun getMusicVideos(limit: Int = 200): List<JellyfinMusicVideo> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val response = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to "MusicVideo",
                        "Recursive" to "true",
                        "SortBy" to "SortName",
                        "SortOrder" to "Ascending",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,Tags,OfficialRating",
                        "Limit" to limit.toString()
                    )
                ).content

                response.items.map { dto ->
                    val primaryTag = dto.imageTags?.get(ImageType.PRIMARY)
                    val backdropTag = dto.backdropImageTags?.firstOrNull()
                    val imageUrl = when {
                        primaryTag != null ->
                            "${currentApi.baseUrl}/Items/${dto.id}/Images/Primary?tag=$primaryTag&api_key=$token"
                        backdropTag != null ->
                            "${currentApi.baseUrl}/Items/${dto.id}/Images/Backdrop/0?tag=$backdropTag&api_key=$token"
                        else -> null
                    }
                    val artistName = formatArtistList(dto.artists)
                        .ifEmpty { dto.albumArtist ?: "Unknown Artist" }
                    val isExplicit = dto.tags?.any {
                        it.equals("ADVISORY:1", ignoreCase = true) ||
                                it.equals("Explicit", ignoreCase = true)
                    } == true || dto.officialRating.equals("Explicit", ignoreCase = true)

                    JellyfinMusicVideo(
                        id = dto.id,
                        title = dto.name ?: "Untitled Video",
                        artist = artistName,
                        year = dto.productionYear?.toString() ?: "",
                        imageUrl = imageUrl,
                        isExplicit = isExplicit
                    )
                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching music videos", e)
                emptyList()
            }
        }

    suspend fun getWrappedReplayPlaylistDetail(
        tab: com.switchlanez08.lunarmusic.wrapped.model.WrappedTab,
        year: Int = java.time.LocalDate.now().year,
        month: Int = java.time.LocalDate.now().monthValue,
        forceNetwork: Boolean = false
    ): JellyfinPlaylistDetail? = withContext(Dispatchers.IO) {
        val stats = getWrappedStats(
            period = tab.apiParam,
            year = year,
            month = month,
            forceNetwork = forceNetwork
        ) ?: return@withContext null

        fun parseFlexibleUuid(raw: String?): UUID? {
            val clean = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: return null
            val dashed = if (clean.length == 32 && !clean.contains("-")) {
                "${clean.substring(0, 8)}-${clean.substring(8, 12)}-${clean.substring(12, 16)}-${clean.substring(16, 20)}-${clean.substring(20)}"
            } else {
                clean
            }
            return runCatching { UUID.fromString(dashed) }.getOrNull()
        }

        val allRoomTracks = if (LibrarySyncManager.isReady()) {
            LibrarySyncManager.dao().getAllTracksOnce()
        } else emptyList()
        val localTracksById = allRoomTracks.associateBy { it.id.replace("-", "").lowercase() }

        val tracks = stats.topSongs.mapNotNull { s ->
            val parsedId = parseFlexibleUuid(s.itemId)
            val room = parsedId?.let { localTracksById[it.toString().replace("-", "").lowercase()] }
                ?: allRoomTracks.firstOrNull {
                    it.title.equals(s.name, ignoreCase = true) &&
                            it.artist.contains(s.artistName, ignoreCase = true)
                }
                ?: allRoomTracks.firstOrNull { it.title.equals(s.name, ignoreCase = true) }

            val uuid = parsedId ?: parseFlexibleUuid(room?.id) ?: return@mapNotNull null
            val albumUuid = parseFlexibleUuid(s.albumId) ?: parseFlexibleUuid(room?.albumId)
            val coverId = s.albumId ?: s.itemId ?: room?.albumId ?: room?.id
            val imgUrl = room?.imageUrl ?: coverId?.let { buildItemPrimaryImageUrl(it, maxWidth = 400) }

            PlayingTrack(
                id = uuid,
                title = s.name.ifBlank { room?.title ?: "" },
                artist = s.artistName.ifBlank { room?.artist ?: "" },
                albumTitle = s.albumName ?: room?.albumTitle ?: "",
                albumId = albumUuid,
                imageUrl = imgUrl,
                isLossless = room?.isLossless ?: false,
                losslessLabel = room?.losslessLabel,
                isExplicit = room?.isExplicit ?: false
            )
        }

        val monthName = java.time.Month.of(month.coerceIn(1, 12)).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
        val shortYear = "'${(year % 100).toString().padStart(2, '0')}"
        val title = when (tab) {
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH -> "$monthName Replay"
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR -> "Replay $shortYear"
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.ALL_TIME -> "Replay All Time"
        }
        val overview = when (tab) {
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.MONTH -> "Your most played songs from $monthName $year."
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.YEAR -> "Your most played tracks of $year, all in one place."
            com.switchlanez08.lunarmusic.wrapped.model.WrappedTab.ALL_TIME -> "Relive your all-time favourite tracks, all in one place."
        }
        val matchedTrackIds = tracks.map { it.id.toString().replace("-", "").lowercase() }.toSet()
        val trackDurationMins = kotlin.math.round(
            stats.topSongs
                .filter { s ->
                    val clean = s.itemId?.replace("-", "")?.lowercase()
                    clean != null && clean in matchedTrackIds
                }
                .sumOf { s ->
                    if (s.playCount > 0 && s.minutes > 0.0) s.minutes / s.playCount else 3.5
                }
        ).toInt()
        val summary = "${tracks.size} ${if (tracks.size == 1) "song" else "songs"}${if (trackDurationMins > 0) ", $trackDurationMins minutes" else ""}"

        JellyfinPlaylistDetail(
            id = UUID.nameUUIDFromBytes("lunar_replay_${tab.name}_${year}_$month".toByteArray()),
            title = title,
            overview = overview,
            imageUrl = tracks.firstOrNull()?.imageUrl,
            lastUpdatedText = "Just Updated",
            summaryText = summary,
            tracks = tracks
        )
    }

    fun buildItemPrimaryImageUrl(itemId: String, maxWidth: Int = 400): String? {
        val currentApi = api ?: return null
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return null
        val token = currentApi.accessToken ?: return null
        val cleanId = itemId.trim().replace("-", "")
        return "$baseUrl/Items/$cleanId/Images/Primary?maxWidth=$maxWidth&quality=90&api_key=$token"
    }

    suspend fun getWrappedStats(
        period: String = "year",
        year: Int = java.time.LocalDate.now().year,
        month: Int = java.time.LocalDate.now().monthValue,
        forceNetwork: Boolean = false
    ): com.switchlanez08.lunarmusic.wrapped.model.WrappedStats? = withContext(Dispatchers.IO) {
        val currentApi = api ?: return@withContext null
        val currentUserId = userId ?: return@withContext null
        val cacheKey = "wrapped_v1_${currentUserId}_${period}_${year}_$month"

        LocalSnapshotCache.getOrFetch(
            key = cacheKey,
            forceNetwork = forceNetwork
        ) {
            val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@getOrFetch null
            val token = currentApi.accessToken ?: return@getOrFetch null
            val url = "$baseUrl/CreedMusic/Wrapped/$currentUserId?period=$period&year=$year&month=$month&limit=99"

            runCatching {
                val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    val authHeader = buildMediaBrowserAuthHeader(token)
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("X-Emby-Authorization", authHeader)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 8_000
                    readTimeout = 20_000
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    return@runCatching null
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()

                val root = org.json.JSONObject(body)
                if (code == 202 || root.optString("status").equals("building", ignoreCase = true)) {
                    return@runCatching null
                }

                fun parseStringList(key: String): List<String> {
                    val arr = root.optJSONArray(key) ?: return emptyList()
                    return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                }

                fun parseSongs(): List<com.switchlanez08.lunarmusic.wrapped.model.WrappedSongItem> {
                    val arr = root.optJSONArray("topSongs") ?: return emptyList()
                    return (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        com.switchlanez08.lunarmusic.wrapped.model.WrappedSongItem(
                            itemId = o.optString("itemId").takeIf { it.isNotBlank() && it != "null" },
                            name = o.optString("name", ""),
                            artistName = o.optString("artistName", ""),
                            albumId = o.optString("albumId").takeIf { it.isNotBlank() && it != "null" },
                            albumName = o.optString("albumName").takeIf { it.isNotBlank() && it != "null" },
                            playCount = o.optInt("playCount", 0),
                            minutes = o.optDouble("minutes", 0.0),
                            hasPrimaryImage = o.optBoolean("hasPrimaryImage", false)
                        )
                    }
                }

                fun parseArtists(): List<com.switchlanez08.lunarmusic.wrapped.model.WrappedArtistItem> {
                    val arr = root.optJSONArray("topArtists") ?: return emptyList()
                    return (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        com.switchlanez08.lunarmusic.wrapped.model.WrappedArtistItem(
                            itemId = o.optString("itemId").takeIf { it.isNotBlank() && it != "null" },
                            name = o.optString("name", ""),
                            playCount = o.optInt("playCount", 0),
                            minutes = o.optDouble("minutes", 0.0),
                            hasPrimaryImage = o.optBoolean("hasPrimaryImage", false)
                        )
                    }
                }

                fun parseAlbums(): List<com.switchlanez08.lunarmusic.wrapped.model.WrappedAlbumItem> {
                    val arr = root.optJSONArray("topAlbums") ?: return emptyList()
                    return (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        com.switchlanez08.lunarmusic.wrapped.model.WrappedAlbumItem(
                            itemId = o.optString("itemId").takeIf { it.isNotBlank() && it != "null" },
                            name = o.optString("name", ""),
                            artistName = o.optString("artistName", ""),
                            playCount = o.optInt("playCount", 0),
                            minutes = o.optDouble("minutes", 0.0),
                            hasPrimaryImage = o.optBoolean("hasPrimaryImage", false)
                        )
                    }
                }

                fun parseShares(key: String): List<com.switchlanez08.lunarmusic.wrapped.model.WrappedShareItem> {
                    val arr = root.optJSONArray(key) ?: return emptyList()
                    return (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        com.switchlanez08.lunarmusic.wrapped.model.WrappedShareItem(
                            name = o.optString("name", ""),
                            playCount = o.optInt("playCount", 0),
                            minutes = o.optDouble("minutes", 0.0),
                            percentage = o.optDouble("percentage", 0.0)
                        )
                    }
                }

                val habitsObj = root.optJSONObject("habits")
                val monthlyArr = habitsObj?.optJSONArray("monthlyMinutes")
                val monthlyList = if (monthlyArr != null) {
                    (0 until monthlyArr.length()).map { monthlyArr.optDouble(it, 0.0) }
                } else emptyList()

                val dailyArr = habitsObj?.optJSONArray("dailyMinutes")
                val dailyList = if (dailyArr != null) {
                    (0 until dailyArr.length()).map { dailyArr.optDouble(it, 0.0) }
                } else emptyList()

                val yearlyObj = habitsObj?.optJSONObject("yearlyMinutes")
                val yearlyMap = mutableMapOf<String, Double>()
                if (yearlyObj != null) {
                    val keys = yearlyObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        yearlyMap[k] = yearlyObj.optDouble(k, 0.0)
                    }
                }

                val parsedTotalMinutes = root.optDouble("totalMinutes", 0.0)
                val parsedTotalPlays = root.optInt("totalPlays", 0)
                val parsedSongs = parseSongs()
                val parsedArtists = parseArtists()
                val parsedAlbums = parseAlbums()
                val hasPeriodData = parsedTotalPlays > 0 ||
                        parsedTotalMinutes > 0.0 ||
                        parsedSongs.isNotEmpty() ||
                        parsedArtists.isNotEmpty() ||
                        parsedAlbums.isNotEmpty()
                if (!hasPeriodData) {
                    return@runCatching null
                }

                com.switchlanez08.lunarmusic.wrapped.model.WrappedStats(
                    period = root.optString("period", period),
                    month = if (root.has("month") && !root.isNull("month")) root.optInt("month") else null,
                    year = root.optInt("year", year),
                    sourceUsed = root.optString("sourceUsed", ""),
                    activeSources = parseStringList("activeSources"),
                    warnings = parseStringList("warnings"),
                    totalMinutes = parsedTotalMinutes,
                    totalPlays = parsedTotalPlays,
                    uniqueSongs = root.optInt("uniqueSongs", 0),
                    uniqueArtists = root.optInt("uniqueArtists", 0),
                    uniqueAlbums = root.optInt("uniqueAlbums", 0),
                    topSongs = parsedSongs,
                    topArtists = parsedArtists,
                    topAlbums = parsedAlbums,
                    topMoods = parseShares("topMoods"),
                    topGenres = parseShares("topGenres"),
                    monthlyMinutes = monthlyList,
                    dailyMinutes = dailyList,
                    yearlyMinutes = yearlyMap,
                    peakHour = habitsObj?.optInt("peakHour", 0) ?: 0,
                    peakDayOfWeek = habitsObj?.optString("peakDayOfWeek", "") ?: "",
                    topMonth = habitsObj?.optString("topMonth", "") ?: "",
                    longestStreakDays = habitsObj?.optInt("longestStreakDays", 0) ?: 0,
                    topClient = habitsObj?.optString("topClient")?.takeIf { it.isNotBlank() && it != "null" }
                )
            }.getOrNull()
        }
    }

    suspend fun getWrappedAlbumTracks(
        albumId: UUID,
        albumName: String,
        albumArtist: String,
        period: String = "year",
        year: Int = java.time.LocalDate.now().year,
        month: Int = java.time.LocalDate.now().monthValue,
        forceNetwork: Boolean = false
    ): List<com.switchlanez08.lunarmusic.wrapped.model.WrappedSongItem>? = withContext(Dispatchers.IO) {
        val currentApi = api ?: return@withContext null
        val currentUserId = userId ?: return@withContext null
        val dashlessAlbumId = albumId.toString().replace("-", "").lowercase()
        val cacheKey = "wrapped_album_v1_${currentUserId}_${dashlessAlbumId}_${period}_${year}_$month"

        LocalSnapshotCache.getOrFetch(
            key = cacheKey,
            forceNetwork = forceNetwork
        ) {
            val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@getOrFetch null
            val token = currentApi.accessToken ?: return@getOrFetch null
            val url = "$baseUrl/CreedMusic/Wrapped/$currentUserId/Album/$dashlessAlbumId?period=$period&year=$year&month=$month"

            runCatching {
                val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    val authHeader = buildMediaBrowserAuthHeader(token)
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("X-Emby-Authorization", authHeader)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 8_000
                    readTimeout = 20_000
                }
                val code = conn.responseCode
                if (code == 202 || code !in 200..299) {
                    conn.disconnect()
                    return@runCatching null
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()

                val root = org.json.JSONObject(body)
                if (root.optString("status").equals("building", ignoreCase = true)) {
                    return@runCatching null
                }
                val arr = root.optJSONArray("tracks") ?: return@runCatching null
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    com.switchlanez08.lunarmusic.wrapped.model.WrappedSongItem(
                        itemId = o.optString("itemId").takeIf { it.isNotBlank() && it != "null" },
                        name = o.optString("name", ""),
                        artistName = o.optString("artistName", "").ifBlank { albumArtist },
                        albumId = dashlessAlbumId,
                        albumName = albumName,
                        playCount = o.optInt("playCount", 0),
                        minutes = o.optDouble("minutes", 0.0),
                        hasPrimaryImage = true
                    )
                }
            }.getOrNull()
        }
    }

    suspend fun getTrackLyrics(itemId: UUID): List<LyricLine> =
        withContext(Dispatchers.IO) {
            DownloadManager.getOfflineLyrics(itemId)?.let { (raw, ext) ->
                val offlineLines = when (ext) {
                    "ttml" -> parseTtml(raw)
                    "lrc" -> parseLrc(raw)
                    else -> parseJellyfinLyricsJson(raw)
                }
                if (offlineLines.isNotEmpty()) return@withContext offlineLines
            }

            val currentApi = api ?: return@withContext emptyList()
            val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: return@withContext emptyList()

            // 1. Try custom TTML endpoint first
            val ttmlLines = runCatching<List<LyricLine>> {
                val conn = (java.net.URL("$baseUrl/TtmlLyrics/$itemId?api_key=$token").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4_000
                    readTimeout = 4_000
                }
                val code = conn.responseCode
                val body = if (code in 200..299) conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else null
                conn.disconnect()
                if (!body.isNullOrBlank()) parseTtml(body) else emptyList()
            }.getOrDefault(emptyList())

            if (ttmlLines.isNotEmpty()) return@withContext ttmlLines

            // 2. Fallback to Jellyfin's built-in /Audio/{id}/Lyrics endpoint (.lrc & Enhanced .lrc)
            runCatching {
                val conn = (java.net.URL("$baseUrl/Audio/$itemId/Lyrics").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", "MediaBrowser Token=\"$token\"")
                    setRequestProperty("Accept", "application/json, text/plain")
                    connectTimeout = 5_000
                    readTimeout = 5_000
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    return@runCatching emptyList()
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                conn.disconnect()
                parseJellyfinLyricsJson(body)
            }.getOrDefault(emptyList())
        }

    private fun parseJellyfinLyricsJson(body: String): List<LyricLine> {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (!trimmed.startsWith("{")) return parseLrc(trimmed)

        val root = org.json.JSONObject(trimmed)
        val lyricsArray = root.optJSONArray("Lyrics") ?: return emptyList()
        val parsed = mutableListOf<LyricLine>()

        for (i in 0 until lyricsArray.length()) {
            val entry = lyricsArray.optJSONObject(i) ?: continue
            if (!entry.has("Start") || entry.isNull("Start")) continue
            val startTicks = entry.optLong("Start", -1L)
            if (startTicks < 0L) continue

            val startMs = startTicks / 10_000L
            val rawText = entry.optString("Text", "").trim()
            if (rawText.isEmpty()) continue

            val cuesArray = entry.optJSONArray("Cues")
            if (cuesArray != null && cuesArray.length() > 0) {
                val cueWords = mutableListOf<com.switchlanez08.lunarmusic.ui.screens.nowplaying.LyricWord>()
                for (c in 0 until cuesArray.length()) {
                    val cue = cuesArray.optJSONObject(c) ?: continue
                    val posStart = cue.optInt("Position", -1)
                    val posEnd = cue.optInt("EndPosition", -1)
                    val cueStartTicks = cue.optLong("Start", -1L)
                    val cueEndTicks = cue.optLong("End", -1L)
                    if (posStart < 0 || posEnd <= posStart || posEnd > rawText.length || cueStartTicks < 0L) continue

                    var sliceEnd = posEnd
                    while (sliceEnd < rawText.length && rawText[sliceEnd].isWhitespace()) {
                        sliceEnd++
                    }
                    val wordText = rawText.substring(posStart, sliceEnd)
                    val wStartMs = cueStartTicks / 10_000L
                    val wEndMs = if (cueEndTicks > cueStartTicks) cueEndTicks / 10_000L else -1L
                    if (wordText.isNotEmpty()) {
                        cueWords += com.switchlanez08.lunarmusic.ui.screens.nowplaying.LyricWord(
                            startMs = wStartMs,
                            text = wordText,
                            endMs = wEndMs
                        )
                    }
                }

                if (cueWords.isNotEmpty() && cueWords.joinToString("") { it.text } == rawText) {
                    val lineStart = cueWords.first().startMs
                    val lineEnd = cueWords.last().endMs.takeIf { it > lineStart } ?: Long.MAX_VALUE
                    parsed += LyricLine(
                        startMs = lineStart,
                        text = rawText,
                        words = cueWords,
                        endMs = lineEnd
                    )
                    continue
                }
            }

            val (cleanText, words) = parseEnhancedLrcWords(rawText, startMs)
            if (cleanText.isNotEmpty()) {
                val lineStart = words.firstOrNull()?.startMs ?: startMs
                val lineEnd = words.lastOrNull()?.endMs?.takeIf { it > lineStart } ?: Long.MAX_VALUE
                parsed += LyricLine(
                    startMs = lineStart,
                    text = cleanText,
                    words = words,
                    endMs = lineEnd
                )
            }
        }
        return parsed.sortedBy { it.startMs }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        loadPersistedNormalizations(context.applicationContext)
        if (jellyfin == null) {
            jellyfin = createJellyfin {
                this.context = context.applicationContext
                clientInfo = ClientInfo(name = "Lunar Music", version = "1.3.1")
                deviceInfo = org.jellyfin.sdk.model.DeviceInfo(
                    id = "lunar-music-${android.os.Build.MODEL.replace(" ", "-")}",
                    name = android.os.Build.MODEL
                )
            }
        }
    }

    fun restoreSavedSession(context: Context): Boolean {
        return runCatching {
            init(context)
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedUrl = prefs.getString(KEY_SERVER_URL, null) ?: return false
            val fallbackUrl = prefs.getString(KEY_FALLBACK_URL, null)?.takeIf { it.isNotBlank() }
            val savedToken = prefs.getString(KEY_ACCESS_TOKEN, null) ?: return false
            val savedUserIdStr = prefs.getString(KEY_USER_ID, null) ?: return false

            val parsedUserId = UUID.fromString(savedUserIdStr)
            val client = jellyfin ?: return false

            api = client.createApi(baseUrl = savedUrl, accessToken = savedToken)
            userId = parsedUserId

            if (fallbackUrl != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    if (!isServerReachable(savedUrl, timeoutMs = 2000) && isServerReachable(fallbackUrl, timeoutMs = 3000)) {
                        android.util.Log.i("JellyfinManager", "Primary unreachable; switched to fallback URL: $fallbackUrl")
                        api = client.createApi(baseUrl = fallbackUrl, accessToken = savedToken)
                    }
                }
            }
            true
        }.getOrElse { e ->
            android.util.Log.e("JellyfinManager", "Failed to restore saved session", e)
            false
        }
    }

    fun logout() {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
            clear()
        }
        LocalSnapshotCache.clearAll()
        api = null
        userId = null
    }


    private fun formatAlbumRuntime(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        return when {
            hours > 0 && minutes > 0 -> "$hours ${if (hours == 1L) "hour" else "hours"} $minutes ${if (minutes == 1L) "minute" else "minutes"}"
            hours > 0 -> "$hours ${if (hours == 1L) "hour" else "hours"}"
            else -> "$minutes ${if (minutes == 1L) "minute" else "minutes"}"
        }
    }

    private fun formatRelativeUpdatedTime(dateTime: java.time.LocalDateTime?): String {
        if (dateTime == null) return "Just Updated"
        return runCatching {
            val instant = dateTime.atZone(java.time.ZoneOffset.UTC).toInstant()
            val diffSeconds = java.time.Duration.between(instant, java.time.Instant.now()).seconds.coerceAtLeast(0L)
            val minutes = diffSeconds / 60L
            val hours = diffSeconds / 3600L
            val days = diffSeconds / 86_400L
            when {
                minutes < 1L -> "Just Updated"
                minutes < 60L -> "Updated $minutes ${if (minutes == 1L) "minute" else "minutes"} ago"
                hours < 24L -> "Updated $hours ${if (hours == 1L) "hour" else "hours"} ago"
                else -> "Updated $days ${if (days == 1L) "day" else "days"} ago"
            }
        }.getOrDefault("Just Updated")
    }

    private fun formatAudioQuality(
        container: String?,
        codec: String?,
        profile: String? = null,
        channelLayout: String? = null,
        channels: Int? = null,
        bitDepth: Int?,
        sampleRate: Int?,
        bitRate: Int?
    ): Pair<Boolean, String?> {
        val cleanContainer = container?.lowercase() ?: ""
        val cleanCodec = codec?.lowercase() ?: ""
        val cleanProfile = profile?.lowercase() ?: ""
        val cleanLayout = channelLayout?.lowercase() ?: ""
        val kbps = (bitRate ?: 0) / 1000

        // 1. Dolby Atmos / Spatial Audio detection
        val isDolbyAtmos = cleanProfile.contains("atmos") ||
                cleanProfile.contains("joc") ||
                cleanLayout.contains("atmos") ||
                cleanCodec in listOf("eac3", "ec-3", "ac3", "truehd", "mlp") ||
                ((channels ?: 0) > 2 && cleanCodec !in listOf("flac", "alac", "wav", "pcm", "pcm_s16le", "pcm_s24le"))

        if (isDolbyAtmos) {
            return false to "Dolby Atmos"
        }

        // 2. Lossless vs. Hi-Res Lossless (Hi-Res: > 48 kHz, > 16-bit, or > 1,450 kbps lossless)
        val isLossless = cleanContainer in listOf("flac", "alac", "wav", "aiff", "ape", "dsf", "wv") ||
                cleanCodec in listOf("flac", "alac", "pcm", "pcm_s16le", "pcm_s24le", "ape", "dsd") ||
                (cleanContainer == "m4a" && (kbps > 450 || (bitDepth != null && bitDepth >= 16)))

        if (isLossless) {
            val isHiRes = sampleRate != null && sampleRate > 48000
            val label = if (isHiRes) "Hi-Res Lossless" else "Lossless"
            return true to label
        }

        // 3. Lossy tiers: High Quality (>= 192 kbps) vs High Efficiency (< 192 kbps)
        val lossyLabel = when {
            kbps >= 192 -> "High Quality"
            kbps > 0 || cleanCodec.isNotEmpty() || cleanContainer.isNotEmpty() -> "High Efficiency"
            else -> null
        }
        return false to lossyLabel
    }

    internal fun isHomeOnlyPlaylist(tags: List<String>?): Boolean {
        if (tags.isNullOrEmpty()) return false
        return tags.any {
            it.equals("MOOD", ignoreCase = true) ||
                    it.equals("SARS", ignoreCase = true) ||
                    it.equals("RADIO", ignoreCase = true)
        }
    }

    internal fun extractTagGenres(tags: List<String>?): List<String> {
        if (tags.isNullOrEmpty()) return emptyList()
        return tags.mapNotNull { tag ->
            when {
                tag.startsWith("GENRE:", ignoreCase = true) ->
                    tag.substringAfter(':').trim().takeIf { it.isNotEmpty() }
                tag.startsWith("GENRE=", ignoreCase = true) ->
                    tag.substringAfter('=').trim().takeIf { it.isNotEmpty() }
                else -> null
            }
        }.distinctBy { it.lowercase() }
    }

    internal fun resolveItemGenres(item: org.jellyfin.sdk.model.api.BaseItemDto): List<String> {
        val tagGenres = extractTagGenres(item.tags)
        return tagGenres.ifEmpty { item.genres.orEmpty() }
    }

    internal fun resolveReleaseCategory(tags: List<String>?): ReleaseCategory {
        if (tags.isNullOrEmpty()) return ReleaseCategory.ALBUM
        val normalized = tags.map { it.trim().replace('=', ':').uppercase() }
        return when {
            normalized.any {
                it == "RELEASETYPE:COMPILATION" ||
                        it == "RELEASETYPE:SOUNDTRACK" ||
                        it == "COMPILATION" ||
                        it == "SOUNDTRACK"
            } -> ReleaseCategory.COMPILATION_SOUNDTRACK
            normalized.any {
                it == "RELEASETYPE:MIXTAPE" || it == "MIXTAPE"
            } -> ReleaseCategory.MIXTAPE
            normalized.any {
                it == "RELEASETYPE:SINGLE" ||
                        it == "RELEASETYPE:EP" ||
                        it.startsWith("RELEASETYPE:SINGLE;") ||
                        it.startsWith("RELEASETYPE:EP;") ||
                        it.startsWith("RELEASETYPE:ALBUM;SINGLE") ||
                        it.startsWith("RELEASETYPE:ALBUM;EP")
            } -> ReleaseCategory.SINGLE_EP
            else -> ReleaseCategory.ALBUM
        }
    }

    internal fun resolveIsEssential(tags: List<String>?, itemId: UUID? = null): Boolean {
        if (itemId != null) {
            val localOverride = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.getString("album_essential_override_$itemId", null)
            if (localOverride == "true") return true
            if (localOverride == "false") return false
        }
        if (tags.isNullOrEmpty()) return false
        return tags.any { tag ->
            tag.equals("Essential", ignoreCase = true) ||
                    tag.equals("Essentials", ignoreCase = true) ||
                    tag.startsWith("ESSENTIAL:", ignoreCase = true) ||
                    tag.startsWith("ESSENTIAL=", ignoreCase = true)
        }
    }

    internal fun resolveIsExplicit(item: org.jellyfin.sdk.model.api.BaseItemDto): Boolean {
        val rating = item.officialRating?.trim() ?: ""
        val isRatedExplicit = rating.equals("R", ignoreCase = true) ||
                rating.equals("Explicit", ignoreCase = true)
        val hasExplicitTag = item.tags?.any {
            it.equals("ADVISORY:1", ignoreCase = true) ||
                    it.equals("Explicit", ignoreCase = true)
        } == true
        return isRatedExplicit || hasExplicitTag
    }

    suspend fun login(serverUrl: String, username: String, password: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val normalizedUrl = serverUrl.trim().removeSuffix("/").let { raw ->
                if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                    raw
                } else {
                    "http://$raw"
                }
            }

            val client = jellyfin ?: return@withContext Result.failure(Exception("SDK not initialized"))
            var lastError: Throwable? = null

            // Retry up to 3 times automatically so cold-starting servers succeed on a single tap
            for (attempt in 1..3) {
                try {
                    // Warm up connection / wake server before authenticating
                    val pingConn = (java.net.URL("$normalizedUrl/System/Info/Public").openConnection() as java.net.HttpURLConnection).apply {
                        connectTimeout = 8_000
                        readTimeout = 8_000
                        requestMethod = "GET"
                    }
                    try {
                        pingConn.responseCode
                    } finally {
                        pingConn.disconnect()
                    }

                    val tempApi = client.createApi(baseUrl = normalizedUrl)
                    val response = AuthenticationApi(tempApi).authenticateUserByName(
                        username = username,
                        password = password
                    ).content

                    val token = response.accessToken ?: throw Exception("Missing access token")
                    val uid = response.user?.id ?: throw Exception("Missing user ID")

                    tempApi.update(accessToken = token)
                    userId = uid
                    api = tempApi

                    appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
                        putString(KEY_SERVER_URL, normalizedUrl)
                        putString(KEY_ACCESS_TOKEN, token)
                        putString(KEY_USER_ID, uid.toString())
                    }

                    return@withContext Result.success(Unit)
                } catch (e: Throwable) {
                    lastError = e
                    android.util.Log.w("JellyfinManager", "Login attempt $attempt failed: ${e.message}")
                    if (attempt < 3) {
                        delay(800)
                    }
                }
            }

            Result.failure(lastError ?: Exception("Could not connect to server."))
        }

    data class FullSyncBundle(
        val artists: List<ArtistEntity>,
        val albums: List<AlbumEntity>,
        val tracks: List<TrackEntity>,
        val playlists: List<PlaylistEntity>,
        val playlistTracks: List<PlaylistTrackEntity>
    )

    suspend fun fetchFullSyncBundle(): FullSyncBundle? = withContext(Dispatchers.IO) {
        val currentApi = api ?: return@withContext null
        val currentUserId = userId ?: return@withContext null
        val token = currentApi.accessToken ?: ""
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext null

        runCatching {
            coroutineScope {
                val artistsDeferred = async {
                    val out = mutableListOf<org.jellyfin.sdk.model.api.BaseItemDto>()
                    var start = 0
                    while (true) {
                        val res = currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Artists/AlbumArtists",
                            queryParameters = mapOf(
                                "UserId" to currentUserId.toString(),
                                "EnableUserData" to "true",
                                "Fields" to "PrimaryImageAspectRatio,BackdropImageTags,Overview,Genres,ProductionLocations,PremiereDate,UserData,SortName",
                                "SortBy" to ItemSortBy.SORT_NAME.serialName,
                                "SortOrder" to SortOrder.ASCENDING.serialName,
                                "StartIndex" to start.toString(),
                                "Limit" to "500",
                                "EnableTotalRecordCount" to "true"
                            )
                        ).content
                        out.addAll(res.items)
                        if (res.items.isEmpty() || (res.totalRecordCount > 0 && out.size >= res.totalRecordCount)) break
                        start += res.items.size
                    }
                    out
                }

                val albumsDeferred = async {
                    val out = mutableListOf<org.jellyfin.sdk.model.api.BaseItemDto>()
                    var start = 0
                    while (true) {
                        val res = currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                                "Recursive" to "true",
                                "EnableUserData" to "true",
                                "Fields" to "PrimaryImageAspectRatio,Overview,ProductionYear,PremiereDate,DateCreated,OfficialRating,Genres,Tags,UserData,AlbumArtists,SortName",
                                "SortBy" to ItemSortBy.SORT_NAME.serialName,
                                "SortOrder" to SortOrder.ASCENDING.serialName,
                                "StartIndex" to start.toString(),
                                "Limit" to "1000",
                                "EnableTotalRecordCount" to "true"
                            )
                        ).content
                        out.addAll(res.items)
                        if (res.items.isEmpty() || (res.totalRecordCount > 0 && out.size >= res.totalRecordCount)) break
                        start += res.items.size
                    }
                    out
                }

                val tracksDeferred = async {
                    val out = mutableListOf<org.jellyfin.sdk.model.api.BaseItemDto>()
                    var start = 0
                    while (true) {
                        val res = currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                                "Recursive" to "true",
                                "EnableUserData" to "true",
                                "Fields" to "OfficialRating,Genres,Tags,DateCreated,PremiereDate,UserData",
                                "EnableImages" to "false",
                                "StartIndex" to start.toString(),
                                "Limit" to "5000",
                                "EnableTotalRecordCount" to "true"
                            )
                        ).content
                        out.addAll(res.items)
                        if (res.items.isEmpty() || (res.totalRecordCount > 0 && out.size >= res.totalRecordCount)) break
                        start += res.items.size
                    }
                    out
                }

                val playlistsDeferred = async {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                            "Recursive" to "true",
                            "EnableUserData" to "true",
                            "Fields" to "PrimaryImageAspectRatio,Overview,ChildCount,Tags,UserData,DateCreated,DateLastMediaAdded",
                            "SortBy" to ItemSortBy.SORT_NAME.serialName,
                            "SortOrder" to SortOrder.ASCENDING.serialName
                        )
                    ).content.items.filterNot { isHomeOnlyPlaylist(it.tags) }
                }

                val rawArtists = artistsDeferred.await()
                val rawAlbums = albumsDeferred.await()
                val rawTracks = tracksDeferred.await()
                val rawPlaylists = playlistsDeferred.await()

                val artistEntities = rawArtists.map { item ->
                    val isFav = item.userData?.isFavorite == true
                    setLocalFavorite(item.id, isFav)
                    val primaryUrl = if (!item.imageTags.isNullOrEmpty()) "$baseUrl/Items/${item.id}/Images/Primary?api_key=$token" else null
                    val heroUrl = when {
                        !item.backdropImageTags.isNullOrEmpty() -> "$baseUrl/Items/${item.id}/Images/Backdrop/0?api_key=$token"
                        else -> primaryUrl
                    }
                    val logoTag = item.imageTags?.get(ImageType.LOGO)
                    val logoUrl = if (logoTag != null) "$baseUrl/Items/${item.id}/Images/Logo?tag=$logoTag&api_key=$token" else null
                    val born = item.premiereDate?.let { dt ->
                        val m = dt.month.name.lowercase().replaceFirstChar { it.uppercase() }
                        "${dt.dayOfMonth} $m ${dt.year}"
                    }
                    ArtistEntity(
                        id = item.id.toString(),
                        name = item.name ?: "Unknown Artist",
                        imageUrl = primaryUrl,
                        heroImageUrl = heroUrl,
                        logoImageUrl = logoUrl,
                        bio = item.overview ?: "",
                        genresText = resolveItemGenres(item).joinToString("||"),
                        originLocation = item.productionLocations?.firstOrNull(),
                        birthDateText = born,
                        isFavorite = isFav
                    )
                }

                val albumDtoById = rawAlbums.associateBy { it.id }

                val trackEntities = rawTracks.map { item ->
                    val isFav = item.userData?.isFavorite == true
                    setLocalFavorite(item.id, isFav)
                    val source = item.mediaSources?.firstOrNull()
                    val audioStream = source?.mediaStreams?.firstOrNull {
                        it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                    }
                    val (lossless, qualityLabel) = formatAudioQuality(
                        container = source?.container,
                        codec = audioStream?.codec,
                        profile = audioStream?.profile,
                        channelLayout = audioStream?.channelLayout,
                        channels = audioStream?.channels,
                        bitDepth = audioStream?.bitDepth,
                        sampleRate = audioStream?.sampleRate,
                        bitRate = audioStream?.bitRate
                    )
                    val albFallback = item.albumId?.let { albumDtoById[it] }
                    val resolvedYear = item.productionYear ?: albFallback?.productionYear ?: 0
                    val itemPremiere = item.premiereDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                    val albPremiere = albFallback?.premiereDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                    val resolvedPremiere = if (itemPremiere > 0L) itemPremiere else albPremiere
                    val trackGenres = resolveItemGenres(item).joinToString(", ").ifBlank {
                        albFallback?.let { resolveItemGenres(it).joinToString(", ") }.orEmpty()
                    }
                    val inheritedAlbumTags = albFallback?.tags.orEmpty().filterNot { tag ->
                        val t = tag.trim()
                        t.equals("Popular", ignoreCase = true) ||
                                t.startsWith("TopTracks:", ignoreCase = true) ||
                                t.startsWith("TopTracks=", ignoreCase = true)
                    }
                    val mergedTags = (item.tags.orEmpty() + inheritedAlbumTags).distinct()
                    val artId = item.albumId ?: item.id

                    TrackEntity(
                        id = item.id.toString(),
                        albumId = item.albumId?.toString() ?: "",
                        albumTitle = item.album ?: "Single",
                        discNumber = item.parentIndexNumber ?: 1,
                        trackNumber = item.indexNumber ?: 1,
                        title = item.name ?: "Unknown Track",
                        artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                        imageUrl = "$baseUrl/Items/$artId/Images/Primary?api_key=$token",
                        isLossless = lossless,
                        losslessLabel = qualityLabel,
                        isExplicit = resolveIsExplicit(item),
                        isFavorite = isFav,
                        isPopular = item.tags?.any { it.equals("Popular", ignoreCase = true) } == true,
                        year = resolvedYear,
                        premiereDateEpoch = resolvedPremiere,
                        dateCreatedEpoch = item.dateCreated?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L,
                        lastPlayedEpoch = item.userData?.lastPlayedDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L,
                        playCount = item.userData?.playCount ?: 0,
                        durationTicks = item.runTimeTicks ?: 0L,
                        genresText = trackGenres,
                        tagsText = mergedTags.joinToString("||")
                    )
                }

                val tracksByAlbumId = trackEntities.filter { it.albumId.isNotEmpty() }.groupBy { it.albumId.lowercase() }

                val albumEntities = rawAlbums.map { item ->
                    val isFav = item.userData?.isFavorite == true
                    setLocalFavorite(item.id, isFav)
                    val albTracks = tracksByAlbumId[item.id.toString().lowercase()].orEmpty()
                    val mergedTags = (item.tags.orEmpty() + albTracks.flatMap { it.tagsText.split("||") })
                        .filter { it.isNotBlank() }
                        .distinct()
                    val genresList = resolveItemGenres(item).ifEmpty {
                        albTracks.flatMap { it.genresText.split(",") }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    }
                    val genresShort = genresList.take(2).joinToString("/").ifEmpty { "Music" }
                    val yearVal = item.productionYear ?: 0
                    val genreAndYear = if (yearVal > 0) "$genresShort \u00B7 $yearVal" else genresShort
                    val primaryArtist = item.albumArtists?.firstOrNull()
                    val artistName = primaryArtist?.name ?: item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist"
                    val bestQuality = albTracks.firstOrNull { it.losslessLabel?.startsWith("Hi-Res") == true }?.losslessLabel
                        ?: albTracks.firstOrNull { it.isLossless }?.losslessLabel
                        ?: albTracks.firstOrNull { it.losslessLabel != null }?.losslessLabel
                    val totalSecs = albTracks.sumOf { it.durationTicks / 10_000_000L }
                    val countLabel = "${albTracks.size} ${if (albTracks.size == 1) "song" else "songs"}"
                    val summary = if (totalSecs > 0L) "$countLabel, ${formatAlbumRuntime(totalSecs)}" else countLabel
                    val releaseDateText = item.premiereDate?.let { dt ->
                        val m = dt.month.name.lowercase().replaceFirstChar { it.uppercase() }
                        "${dt.dayOfMonth} $m ${dt.year}"
                    } ?: yearVal.takeIf { it > 0 }?.toString()
                    val rawCopyright = mergedTags.firstOrNull {
                        it.startsWith("COPYRIGHT:", true) || it.startsWith("COPYRIGHT=", true)
                    }?.substringAfter(':')?.substringAfter('=')?.trim()

                    AlbumEntity(
                        id = item.id.toString(),
                        title = item.name ?: "Unknown Album",
                        artistName = artistName,
                        artistId = primaryArtist?.id?.toString(),
                        genreAndYear = genreAndYear,
                        isLossless = albTracks.any { it.isLossless },
                        losslessLabel = bestQuality,
                        isExplicit = resolveIsExplicit(item) || albTracks.any { it.isExplicit },
                        isFavorite = isFav,
                        isEssential = resolveIsEssential(mergedTags, item.id),
                        description = item.overview ?: "",
                        imageUrl = if (!item.imageTags.isNullOrEmpty()) "$baseUrl/Items/${item.id}/Images/Primary?api_key=$token" else null,
                        releaseDateText = releaseDateText,
                        summaryText = summary,
                        labelText = rawCopyright,
                        dateCreatedEpoch = item.dateCreated?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L,
                        productionYear = yearVal,
                        premiereDateEpoch = item.premiereDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L,
                        genresText = genresList.joinToString("||"),
                        tagsText = mergedTags.joinToString("||"),
                        releaseCategory = resolveReleaseCategory(mergedTags).name
                    )
                }

                // Fetch all playlist track lists in parallel chunks of 6 so every playlist is 100% in SQLite
                val allPlaylistTrackLinks = mutableListOf<PlaylistTrackEntity>()
                for (chunk in rawPlaylists.chunked(6)) {
                    val chunkLinks = chunk.map { pl ->
                        async {
                            runCatching {
                                val itemsRes = currentApi.get<BaseItemDtoQueryResult>(
                                    pathTemplate = "/Playlists/${pl.id}/Items",
                                    queryParameters = mapOf(
                                        "UserId" to currentUserId.toString(),
                                        "EnableImages" to "false"
                                    )
                                ).content.items
                                itemsRes.mapIndexed { idx, trackDto ->
                                    PlaylistTrackEntity(
                                        playlistId = pl.id.toString(),
                                        position = idx,
                                        trackId = trackDto.id.toString()
                                    )
                                }
                            }.getOrDefault(emptyList())
                        }
                    }.awaitAll().flatten()
                    allPlaylistTrackLinks.addAll(chunkLinks)
                }

                val playlistEntities = rawPlaylists.map { item ->
                    val isFav = item.userData?.isFavorite == true
                    setLocalFavorite(item.id, isFav)
                    val primaryTag = item.imageTags?.get(ImageType.PRIMARY)
                    val coverUrl = when {
                        primaryTag != null -> "$baseUrl/Items/${item.id}/Images/Primary?tag=$primaryTag&api_key=$token"
                        !item.imageTags.isNullOrEmpty() -> "$baseUrl/Items/${item.id}/Images/Primary?api_key=$token"
                        else -> null
                    }
                    val updatedMs = (item.dateLastMediaAdded ?: item.dateCreated)
                        ?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                    PlaylistEntity(
                        id = item.id.toString(),
                        title = item.name ?: "Untitled Playlist",
                        songCount = item.childCount ?: 0,
                        imageUrl = localCoverUrl(item.id) ?: coverUrl,
                        isFavorite = isFav,
                        overview = SmartPlaylistSerializer.stripMetadata(item.overview),
                        tagsText = item.tags.orEmpty().joinToString("||"),
                        lastUpdatedEpoch = updatedMs
                    )
                }

                FullSyncBundle(
                    artists = artistEntities,
                    albums = albumEntities,
                    tracks = trackEntities,
                    playlists = playlistEntities,
                    playlistTracks = allPlaylistTrackLinks
                )
            }
        }.onFailure { e ->
            android.util.Log.e("JellyfinManager", "fetchFullSyncBundle failed", e)
        }.getOrNull()
    }

    suspend fun fetchDeltaSyncBundle(minDateLastSavedIso: String?): FullSyncBundle? = withContext(Dispatchers.IO) {
        val currentApi = api ?: return@withContext null
        val currentUserId = userId ?: return@withContext null
        val token = currentApi.accessToken ?: ""
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext null

        runCatching {
            coroutineScope {
                val deltaFilter = if (!minDateLastSavedIso.isNullOrBlank()) {
                    mapOf("MinDateLastSaved" to minDateLastSavedIso, "Limit" to "250")
                } else {
                    mapOf("SortBy" to ItemSortBy.DATE_CREATED.serialName, "SortOrder" to SortOrder.DESCENDING.serialName, "Limit" to "75")
                }

                val albumsDeferred = async {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                            "Recursive" to "true",
                            "EnableUserData" to "true",
                            "Fields" to "PrimaryImageAspectRatio,Overview,ProductionYear,PremiereDate,DateCreated,OfficialRating,Genres,Tags,UserData,AlbumArtists,SortName"
                        ) + deltaFilter
                    ).content.items
                }

                val tracksDeferred = async {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                            "Recursive" to "true",
                            "EnableUserData" to "true",
                            "Fields" to "OfficialRating,Genres,Tags,DateCreated,PremiereDate,UserData",
                            "EnableImages" to "false"
                        ) + deltaFilter
                    ).content.items
                }

                val playlistsDeferred = async {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                            "Recursive" to "true",
                            "EnableUserData" to "true",
                            "Fields" to "PrimaryImageAspectRatio,Overview,ChildCount,Tags,UserData,DateCreated,DateLastMediaAdded",
                            "SortBy" to ItemSortBy.SORT_NAME.serialName,
                            "SortOrder" to SortOrder.ASCENDING.serialName
                        )
                    ).content.items.filterNot { isHomeOnlyPlaylist(it.tags) }
                }

                val rawAlbums = albumsDeferred.await()
                val rawTracks = tracksDeferred.await()
                val rawPlaylists = playlistsDeferred.await()

                val neededArtistIds = (rawAlbums.flatMap { it.albumArtists.orEmpty().map { a -> a.id } })
                    .distinct()
                val rawArtists = if (neededArtistIds.isNotEmpty()) {
                    runCatching {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "Ids" to neededArtistIds.joinToString(","),
                                "EnableUserData" to "true",
                                "Fields" to "PrimaryImageAspectRatio,BackdropImageTags,Overview,Genres,ProductionLocations,PremiereDate,UserData,SortName"
                            )
                        ).content.items
                    }.getOrDefault(emptyList())
                } else emptyList()

                val artistEntities = rawArtists.map { item ->
                    val isFav = item.userData?.isFavorite == true
                    setLocalFavorite(item.id, isFav)
                    val primaryUrl = if (!item.imageTags.isNullOrEmpty()) "$baseUrl/Items/${item.id}/Images/Primary?api_key=$token" else null
                    val heroUrl = if (!item.backdropImageTags.isNullOrEmpty()) "$baseUrl/Items/${item.id}/Images/Backdrop/0?api_key=$token" else primaryUrl
                    val logoTag = item.imageTags?.get(ImageType.LOGO)
                    val logoUrl = if (logoTag != null) "$baseUrl/Items/${item.id}/Images/Logo?tag=$logoTag&api_key=$token" else null
                    val born = item.premiereDate?.let { dt ->
                        val m = dt.month.name.lowercase().replaceFirstChar { it.uppercase() }
                        "${dt.dayOfMonth} $m ${dt.year}"
                    }
                    ArtistEntity(
                        id = item.id.toString(),
                        name = item.name ?: "Unknown Artist",
                        imageUrl = primaryUrl,
                        heroImageUrl = heroUrl,
                        logoImageUrl = logoUrl,
                        bio = item.overview ?: "",
                        genresText = resolveItemGenres(item).joinToString("||"),
                        originLocation = item.productionLocations?.firstOrNull(),
                        birthDateText = born,
                        isFavorite = isFav
                    )
                }

                val albumDtoById = rawAlbums.associateBy { it.id }

                val trackEntities = rawTracks.map { item ->
                    val isFav = item.userData?.isFavorite == true
                    setLocalFavorite(item.id, isFav)
                    val source = item.mediaSources?.firstOrNull()
                    val audioStream = source?.mediaStreams?.firstOrNull {
                        it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                    }
                    val (lossless, qualityLabel) = formatAudioQuality(
                        container = source?.container,
                        codec = audioStream?.codec,
                        profile = audioStream?.profile,
                        channelLayout = audioStream?.channelLayout,
                        channels = audioStream?.channels,
                        bitDepth = audioStream?.bitDepth,
                        sampleRate = audioStream?.sampleRate,
                        bitRate = audioStream?.bitRate
                    )
                    val albFallback = item.albumId?.let { albumDtoById[it] }
                    val resolvedYear = item.productionYear ?: albFallback?.productionYear ?: 0
                    val itemPremiere = item.premiereDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                    val albPremiere = albFallback?.premiereDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                    val resolvedPremiere = if (itemPremiere > 0L) itemPremiere else albPremiere
                    val trackGenres = resolveItemGenres(item).joinToString(", ").ifBlank {
                        albFallback?.let { resolveItemGenres(it).joinToString(", ") }.orEmpty()
                    }
                    val mergedTags = (item.tags.orEmpty() + albFallback?.tags.orEmpty()).distinct()
                    val artId = item.albumId ?: item.id

                    TrackEntity(
                        id = item.id.toString(),
                        albumId = item.albumId?.toString() ?: "",
                        albumTitle = item.album ?: "Single",
                        discNumber = item.parentIndexNumber ?: 1,
                        trackNumber = item.indexNumber ?: 1,
                        title = item.name ?: "Unknown Track",
                        artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                        imageUrl = "$baseUrl/Items/$artId/Images/Primary?api_key=$token",
                        isLossless = lossless,
                        losslessLabel = qualityLabel,
                        isExplicit = resolveIsExplicit(item),
                        isFavorite = isFav,
                        isPopular = item.tags?.any { it.equals("Popular", ignoreCase = true) } == true,
                        year = resolvedYear,
                        premiereDateEpoch = resolvedPremiere,
                        dateCreatedEpoch = item.dateCreated?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L,
                        lastPlayedEpoch = item.userData?.lastPlayedDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L,
                        playCount = item.userData?.playCount ?: 0,
                        durationTicks = item.runTimeTicks ?: 0L,
                        genresText = trackGenres,
                        tagsText = mergedTags.joinToString("||")
                    )
                }

                val tracksByAlbumId = trackEntities.filter { it.albumId.isNotEmpty() }.groupBy { it.albumId.lowercase() }

                val albumEntities = rawAlbums.map { item ->
                    val isFav = item.userData?.isFavorite == true
                    setLocalFavorite(item.id, isFav)
                    val albTracks = tracksByAlbumId[item.id.toString().lowercase()].orEmpty()
                    val mergedTags = (item.tags.orEmpty() + albTracks.flatMap { it.tagsText.split("||") })
                        .filter { it.isNotBlank() }
                        .distinct()
                    val genresList = resolveItemGenres(item).ifEmpty {
                        albTracks.flatMap { it.genresText.split(",") }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                    }
                    val genresShort = genresList.take(2).joinToString("/").ifEmpty { "Music" }
                    val yearVal = item.productionYear ?: 0
                    val genreAndYear = if (yearVal > 0) "$genresShort \u00B7 $yearVal" else genresShort
                    val primaryArtist = item.albumArtists?.firstOrNull()
                    val artistName = primaryArtist?.name ?: item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist"
                    val bestQuality = albTracks.firstOrNull { it.losslessLabel?.startsWith("Hi-Res") == true }?.losslessLabel
                        ?: albTracks.firstOrNull { it.isLossless }?.losslessLabel
                        ?: albTracks.firstOrNull { it.losslessLabel != null }?.losslessLabel
                    val totalSecs = albTracks.sumOf { it.durationTicks / 10_000_000L }
                    val countLabel = "${albTracks.size} ${if (albTracks.size == 1) "song" else "songs"}"
                    val summary = if (totalSecs > 0L) "$countLabel, ${formatAlbumRuntime(totalSecs)}" else countLabel
                    val releaseDateText = item.premiereDate?.let { dt ->
                        val m = dt.month.name.lowercase().replaceFirstChar { it.uppercase() }
                        "${dt.dayOfMonth} $m ${dt.year}"
                    } ?: yearVal.takeIf { it > 0 }?.toString()

                    AlbumEntity(
                        id = item.id.toString(),
                        title = item.name ?: "Unknown Album",
                        artistName = artistName,
                        artistId = primaryArtist?.id?.toString(),
                        genreAndYear = genreAndYear,
                        isLossless = albTracks.any { it.isLossless },
                        losslessLabel = bestQuality,
                        isExplicit = resolveIsExplicit(item) || albTracks.any { it.isExplicit },
                        isFavorite = isFav,
                        isEssential = resolveIsEssential(mergedTags, item.id),
                        description = item.overview ?: "",
                        imageUrl = if (!item.imageTags.isNullOrEmpty()) "$baseUrl/Items/${item.id}/Images/Primary?api_key=$token" else null,
                        releaseDateText = releaseDateText,
                        summaryText = summary,
                        labelText = null,
                        dateCreatedEpoch = item.dateCreated?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L,
                        productionYear = yearVal,
                        premiereDateEpoch = item.premiereDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L,
                        genresText = genresList.joinToString("||"),
                        tagsText = mergedTags.joinToString("||"),
                        releaseCategory = resolveReleaseCategory(mergedTags).name
                    )
                }

                // Only re-fetch playlist track links if playlists changed or new tracks arrived
                val allPlaylistTrackLinks = if (rawTracks.isNotEmpty() || rawAlbums.isNotEmpty()) {
                    val links = mutableListOf<PlaylistTrackEntity>()
                    for (chunk in rawPlaylists.chunked(6)) {
                        val chunkLinks = chunk.map { pl ->
                            async {
                                runCatching {
                                    currentApi.get<BaseItemDtoQueryResult>(
                                        pathTemplate = "/Playlists/${pl.id}/Items",
                                        queryParameters = mapOf("UserId" to currentUserId.toString(), "EnableImages" to "false")
                                    ).content.items.mapIndexed { idx, trackDto ->
                                        PlaylistTrackEntity(
                                            playlistId = pl.id.toString(),
                                            position = idx,
                                            trackId = trackDto.id.toString()
                                        )
                                    }
                                }.getOrDefault(emptyList())
                            }
                        }.awaitAll().flatten()
                        links.addAll(chunkLinks)
                    }
                    links
                } else emptyList()

                val playlistEntities = rawPlaylists.map { item ->
                    val isFav = item.userData?.isFavorite == true
                    setLocalFavorite(item.id, isFav)
                    val primaryTag = item.imageTags?.get(ImageType.PRIMARY)
                    val coverUrl = when {
                        primaryTag != null -> "$baseUrl/Items/${item.id}/Images/Primary?tag=$primaryTag&api_key=$token"
                        !item.imageTags.isNullOrEmpty() -> "$baseUrl/Items/${item.id}/Images/Primary?api_key=$token"
                        else -> null
                    }
                    val updatedMs = (item.dateLastMediaAdded ?: item.dateCreated)
                        ?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                    PlaylistEntity(
                        id = item.id.toString(),
                        title = item.name ?: "Untitled Playlist",
                        songCount = item.childCount ?: 0,
                        imageUrl = localCoverUrl(item.id) ?: coverUrl,
                        isFavorite = isFav,
                        overview = SmartPlaylistSerializer.stripMetadata(item.overview),
                        tagsText = item.tags.orEmpty().joinToString("||"),
                        lastUpdatedEpoch = updatedMs
                    )
                }

                FullSyncBundle(
                    artists = artistEntities,
                    albums = albumEntities,
                    tracks = trackEntities,
                    playlists = playlistEntities,
                    playlistTracks = allPlaylistTrackLinks
                )
            }
        }.onFailure { e ->
            android.util.Log.e("JellyfinManager", "fetchDeltaSyncBundle failed", e)
        }.getOrNull()
    }

    suspend fun getAlbums(
        recentlyAdded: Boolean = false,
        limit: Int? = null,
        forceNetwork: Boolean = false
    ): List<JellyfinAlbum> =
        withContext(Dispatchers.IO) {
            if (!forceNetwork && LibrarySyncManager.isReady()) {
                val cached = if (recentlyAdded) {
                    LibrarySyncManager.dao().getRecentAlbumsOnce(limit ?: 20)
                } else {
                    LibrarySyncManager.dao().getAllAlbumsOnce()
                }
                if (cached.isNotEmpty()) {
                    val mapped = cached.mapNotNull { entity ->
                        runCatching {
                            JellyfinAlbum(
                                id = UUID.fromString(entity.id),
                                title = entity.title,
                                artist = entity.artistName,
                                imageUrl = entity.imageUrl,
                                isFavorite = entity.isFavorite,
                                isExplicit = entity.isExplicit
                            )
                        }.getOrNull()
                    }
                    return@withContext if (limit != null) mapped.take(limit) else mapped
                }
            }

            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()

            try {
                val queryParams = buildMap {
                    put("IncludeItemTypes", BaseItemKind.MUSIC_ALBUM.serialName)
                    put("Recursive", "true")
                    put("Fields", "PrimaryImageAspectRatio,OfficialRating,SortName")
                    put("SortBy", if (recentlyAdded) ItemSortBy.DATE_CREATED.serialName else ItemSortBy.SORT_NAME.serialName)
                    put("SortOrder", if (recentlyAdded) SortOrder.DESCENDING.serialName else SortOrder.ASCENDING.serialName)
                    if (limit != null) {
                        put("Limit", limit.toString())
                    }
                }
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = queryParams
                ).content


                result.items.map { item ->
                    val hasImage = !item.imageTags.isNullOrEmpty()
                    val coverUrl = if (hasImage) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=${currentApi.accessToken}"
                    } else {
                        null
                    }

                    JellyfinAlbum(
                        id = item.id,
                        title = item.name ?: "Unknown Album",
                        artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                        imageUrl = coverUrl,
                        isExplicit = resolveIsExplicit(item)
                    )

                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching albums", e)
                emptyList()
            }
        }
    suspend fun getInstantLocalAlbumDetail(albumId: UUID): JellyfinAlbumDetail? =
        withContext(Dispatchers.IO) {
            if (!LibrarySyncManager.isReady()) return@withContext null
            val dao = LibrarySyncManager.dao()
            val albumIdStr = albumId.toString()

            val cachedAlbum = dao.getAllAlbumsOnce().firstOrNull {
                it.id.equals(albumIdStr, ignoreCase = true)
            } ?: return@withContext null

            val localTracks = dao.getAllTracksOnce()
                .filter {
                    it.albumId.equals(albumIdStr, ignoreCase = true) ||
                            (it.albumId.isBlank() &&
                                    it.albumTitle.equals(cachedAlbum.title, ignoreCase = true) &&
                                    it.artist.contains(cachedAlbum.artistName, ignoreCase = true))
                }
                .sortedWith(compareBy({ it.discNumber }, { it.trackNumber }, { it.title }))
                .mapIndexedNotNull { idx, entity ->
                    runCatching {
                        JellyfinTrack(
                            id = UUID.fromString(entity.id),
                            discNumber = entity.discNumber,
                            trackNumber = if (entity.trackNumber > 0) entity.trackNumber else (idx + 1),
                            title = entity.title,
                            artist = entity.artist,
                            isLossless = entity.isLossless,
                            losslessLabel = entity.losslessLabel,
                            isExplicit = entity.isExplicit,
                            isPopular = entity.isPopular
                        )
                    }.getOrNull()
                }

            if (localTracks.isEmpty()) return@withContext null

            val qualityTrack = localTracks.firstOrNull { it.losslessLabel?.startsWith("Hi-Res") == true }
                ?: localTracks.firstOrNull { it.isLossless }
                ?: localTracks.firstOrNull { it.losslessLabel != null }

            JellyfinAlbumDetail(
                id = albumId,
                title = cachedAlbum.title,
                artistName = cachedAlbum.artistName,
                artistId = cachedAlbum.artistId?.let { runCatching { UUID.fromString(it) }.getOrNull() },
                genreAndYear = cachedAlbum.genreAndYear,
                isLossless = localTracks.any { it.isLossless },
                losslessLabel = qualityTrack?.losslessLabel,
                isExplicit = cachedAlbum.isExplicit || localTracks.any { it.isExplicit },
                isFavorite = cachedAlbum.isFavorite,
                description = cachedAlbum.description,
                imageUrl = cachedAlbum.imageUrl,
                releaseDateText = cachedAlbum.releaseDateText,
                summaryText = cachedAlbum.summaryText.ifEmpty {
                    "${localTracks.size} ${if (localTracks.size == 1) "song" else "songs"}"
                },
                copyrightText = cachedAlbum.labelText,
                tracks = localTracks
            )
        }

    suspend fun getAlbumCoreDetails(albumId: UUID): JellyfinAlbumDetail? =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""

            try {
                // 1. Fetch album metadata and lightweight tracklist IN PARALLEL (no MediaSources = zero disk probing)
                val (albumDto, tracksResult) = coroutineScope {
                    val albumDeferred = async {
                        currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                            pathTemplate = "/Items/$albumId",
                            queryParameters = mapOf("userId" to currentUserId.toString())
                        ).content
                    }

                    val tracksDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "ParentId" to albumId.toString(),
                                "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                                "Fields" to "OfficialRating,Tags",
                                "SortBy" to "ParentIndexNumber,IndexNumber,SortName",
                                "SortOrder" to "Ascending"
                            )
                        ).content
                    }

                    albumDeferred.await() to tracksDeferred.await()
                }

                val tracks = tracksResult.items.mapIndexed { index, item ->
                    val trackExplicit = resolveIsExplicit(item)
                    val trackPopular = item.tags?.any { it.equals("Popular", ignoreCase = true) } == true

                    JellyfinTrack(
                        id = item.id,
                        discNumber = item.parentIndexNumber ?: 1,
                        trackNumber = item.indexNumber ?: (index + 1),
                        title = item.name ?: "Unknown Track",
                        artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                        isLossless = false,
                        losslessLabel = null,
                        isExplicit = trackExplicit,
                        isPopular = trackPopular
                    )
                }

                val genresText = resolveItemGenres(albumDto).take(2).joinToString("/").ifEmpty { "Music" }
                val yearText = albumDto.productionYear?.toString()
                val genreAndYear = if (yearText != null) "$genresText · $yearText" else genresText

                val hasImage = !albumDto.imageTags.isNullOrEmpty()
                val coverUrl = if (hasImage) {
                    "${currentApi.baseUrl}/Items/${albumDto.id}/Images/Primary?api_key=$token"
                } else null

                val primaryArtist = albumDto.albumArtists?.firstOrNull()
                val artistName = primaryArtist?.name
                    ?: albumDto.albumArtist
                    ?: albumDto.artists?.firstOrNull()
                    ?: "Unknown Artist"

                val totalSeconds = tracksResult.items.sumOf { (it.runTimeTicks ?: 0L) / 10_000_000L }
                val songCountLabel = "${tracks.size} ${if (tracks.size == 1) "song" else "songs"}"
                val summaryText = if (totalSeconds > 0L) "$songCountLabel, ${formatAlbumRuntime(totalSeconds)}" else songCountLabel

                val releaseDateText = albumDto.premiereDate?.let { dt ->
                    val monthName = dt.month.name.lowercase().replaceFirstChar { it.uppercase() }
                    "${dt.dayOfMonth} $monthName ${dt.year}"
                } ?: albumDto.productionYear?.toString()

                val rawCopyrightTag = albumDto.tags?.firstOrNull {
                    it.startsWith("COPYRIGHT:", ignoreCase = true) ||
                            it.startsWith("COPYRIGHT=", ignoreCase = true)
                } ?: tracksResult.items.firstNotNullOfOrNull { item ->
                    item.tags?.firstOrNull {
                        it.startsWith("COPYRIGHT:", ignoreCase = true) ||
                                it.startsWith("COPYRIGHT=", ignoreCase = true)
                    }
                }

                val copyrightText = rawCopyrightTag
                    ?.substringAfter(':')
                    ?.substringAfter('=')
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }

                JellyfinAlbumDetail(
                    id = albumDto.id,
                    title = albumDto.name ?: "Unknown Album",
                    artistName = artistName,
                    artistId = primaryArtist?.id,
                    genreAndYear = genreAndYear,
                    isLossless = false,
                    losslessLabel = null,
                    isExplicit = resolveIsExplicit(albumDto) || tracks.any { it.isExplicit },
                    description = albumDto.overview ?: "",
                    imageUrl = coverUrl,
                    releaseDateText = releaseDateText,
                    summaryText = summaryText,
                    copyrightText = copyrightText,
                    tracks = tracks,
                    isFavorite = albumDto.userData?.isFavorite == true,
                    isEssential = resolveIsEssential(albumDto.tags, albumDto.id)
                )
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching core album details", e)
                null
            }
        }

    suspend fun getAlbumDetails(
        albumId: UUID,
        forceNetwork: Boolean = false
    ): JellyfinAlbumDetail? {
        if (!forceNetwork) {
            val cachedSnap = LocalSnapshotCache.getOrFetch<JellyfinAlbumDetail>(
                key = "album_detail_$albumId",
                forceNetwork = false
            ) { null }
            if (cachedSnap != null) return cachedSnap

            val localFromRoom = getInstantLocalAlbumDetail(albumId)
            if (localFromRoom != null) return localFromRoom
        }
        return LocalSnapshotCache.getOrFetch(
            key = "album_detail_$albumId",
            forceNetwork = forceNetwork
        ) {
            fetchAlbumDetailsFromNetwork(albumId)
        }
    }

    private suspend fun fetchAlbumDetailsFromNetwork(albumId: UUID): JellyfinAlbumDetail? =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""

            try {
                // Full network fetch (includes MediaSources for Lossless/Hi-Res badge + Videos + More by Artist)
                val (albumDto, tracksResult) = coroutineScope {
                    val albumDeferred = async {
                        currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                            pathTemplate = "/Items/$albumId",
                            queryParameters = mapOf("userId" to currentUserId.toString())
                        ).content
                    }

                    val tracksDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "ParentId" to albumId.toString(),
                                "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                                "Fields" to "MediaSources,OfficialRating,Tags",
                                "SortBy" to "ParentIndexNumber,IndexNumber,SortName",
                                "SortOrder" to "Ascending"
                            )
                        ).content
                    }

                    albumDeferred.await() to tracksDeferred.await()
                }


                val tracks = tracksResult.items.mapIndexed { index, item ->
                    val source = item.mediaSources?.firstOrNull()
                    val audioStream = source?.mediaStreams?.firstOrNull {
                        it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                    }
                    val (lossless, qualityLabel) = formatAudioQuality(
                        container = source?.container,
                        codec = audioStream?.codec,
                        profile = audioStream?.profile,
                        channelLayout = audioStream?.channelLayout,
                        channels = audioStream?.channels,
                        bitDepth = audioStream?.bitDepth,
                        sampleRate = audioStream?.sampleRate,
                        bitRate = audioStream?.bitRate
                    )

                    val trackExplicit = resolveIsExplicit(item)
                    val trackPopular = item.tags?.any {
                        it.equals("Popular", ignoreCase = true)
                    } == true

                    JellyfinTrack(
                        id = item.id,
                        discNumber = item.parentIndexNumber ?: 1,
                        trackNumber = item.indexNumber ?: (index + 1),
                        title = item.name ?: "Unknown Track",
                        artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                        isLossless = lossless,
                        losslessLabel = qualityLabel,
                        isExplicit = trackExplicit,
                        isPopular = trackPopular
                    )
                }

                val genresText = resolveItemGenres(albumDto).take(2).joinToString("/").ifEmpty { "Music" }
                val yearText = albumDto.productionYear?.toString()
                val genreAndYear = if (yearText != null) "$genresText · $yearText" else genresText

                val hasImage = !albumDto.imageTags.isNullOrEmpty()
                val coverUrl = if (hasImage) {
                    "${currentApi.baseUrl}/Items/${albumDto.id}/Images/Primary?api_key=$token"
                } else {
                    null
                }

                val primaryArtist = albumDto.albumArtists?.firstOrNull()
                val artistName = primaryArtist?.name
                    ?: albumDto.albumArtist
                    ?: albumDto.artists?.firstOrNull()
                    ?: "Unknown Artist"

                val albumQualityTrack = tracks.firstOrNull { it.losslessLabel?.startsWith("Hi-Res") == true }
                    ?: tracks.firstOrNull { it.isLossless }
                    ?: tracks.firstOrNull { it.losslessLabel != null }

                val albumExplicit = resolveIsExplicit(albumDto) || tracks.any { it.isExplicit }

                val totalSeconds = tracksResult.items.sumOf { (it.runTimeTicks ?: 0L) / 10_000_000L }
                val songCountLabel = "${tracks.size} ${if (tracks.size == 1) "song" else "songs"}"
                val summaryText = if (totalSeconds > 0L) {
                    "$songCountLabel, ${formatAlbumRuntime(totalSeconds)}"
                } else {
                    songCountLabel
                }

                val releaseDateText = albumDto.premiereDate?.let { dt ->
                    val monthName = dt.month.name.lowercase().replaceFirstChar { it.uppercase() }
                    "${dt.dayOfMonth} $monthName ${dt.year}"
                } ?: albumDto.productionYear?.toString()

                val rawCopyrightTag = albumDto.tags?.firstOrNull {
                    it.startsWith("COPYRIGHT:", ignoreCase = true) ||
                            it.startsWith("COPYRIGHT=", ignoreCase = true)
                } ?: tracksResult.items.firstNotNullOfOrNull { item ->
                    item.tags?.firstOrNull {
                        it.startsWith("COPYRIGHT:", ignoreCase = true) ||
                                it.startsWith("COPYRIGHT=", ignoreCase = true)
                    }
                }

                val copyrightText = rawCopyrightTag
                    ?.substringAfter(':')
                    ?.substringAfter('=')
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }

                val resolvedArtistId = primaryArtist?.id
                val trackTitlesLower = tracks.map { it.title.lowercase().trim() }.toSet()

                // Fetch Music Videos and More by [Artist] IN PARALLEL
                val (albumMusicVideos, moreByArtist) = if (resolvedArtistId != null) {
                    coroutineScope {
                        val videosDeferred = async {
                            runCatching {
                                currentApi.get<BaseItemDtoQueryResult>(
                                    pathTemplate = "/Users/$currentUserId/Items",
                                    queryParameters = mapOf(
                                        "UserId" to currentUserId.toString(),
                                        "ArtistIds" to resolvedArtistId.toString(),
                                        "IncludeItemTypes" to BaseItemKind.MUSIC_VIDEO.serialName,
                                        "Recursive" to "true",
                                        "Fields" to "PrimaryImageAspectRatio,ProductionYear,OfficialRating,Tags",
                                        "Limit" to "25"
                                    )
                                ).content.items
                                    .filter { item ->
                                        item.albumId == albumId ||
                                                item.album.equals(albumDto.name, ignoreCase = true) ||
                                                (item.name != null && item.name!!.lowercase().trim() in trackTitlesLower)
                                    }
                                    .map { item ->
                                        val hasImg = !item.imageTags.isNullOrEmpty()
                                        JellyfinMusicVideo(
                                            id = item.id,
                                            title = item.name ?: "Music Video",
                                            artist = item.artists?.joinToString(" & ") ?: artistName,
                                            year = item.productionYear?.toString() ?: "",
                                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                                            isExplicit = resolveIsExplicit(item)
                                        )
                                    }
                            }.getOrDefault(emptyList())
                        }

                        val moreDeferred = async {
                            runCatching {
                                currentApi.get<BaseItemDtoQueryResult>(
                                    pathTemplate = "/Users/$currentUserId/Items",
                                    queryParameters = mapOf(
                                        "UserId" to currentUserId.toString(),
                                        "AlbumArtistIds" to resolvedArtistId.toString(),
                                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                                        "Recursive" to "true",
                                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Tags",
                                        "SortBy" to "ProductionYear,SortName",
                                        "SortOrder" to "Descending",
                                        "Limit" to "15"
                                    )
                                ).content.items
                                    .filter { it.id != albumId }
                                    .map { item ->
                                        val hasImg = !item.imageTags.isNullOrEmpty()
                                        JellyfinAlbum(
                                            id = item.id,
                                            title = item.name ?: "Unknown Album",
                                            artist = item.albumArtist ?: artistName,
                                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                                            isExplicit = resolveIsExplicit(item)
                                        )
                                    }
                            }.getOrDefault(emptyList())
                        }

                        videosDeferred.await() to moreDeferred.await()
                    }
                } else {
                    emptyList<JellyfinMusicVideo>() to emptyList<JellyfinAlbum>()
                }

                JellyfinAlbumDetail(
                    id = albumDto.id,
                    title = albumDto.name ?: "Unknown Album",
                    artistName = artistName,
                    artistId = primaryArtist?.id,
                    genreAndYear = genreAndYear,
                    isLossless = tracks.any { it.isLossless },
                    losslessLabel = albumQualityTrack?.losslessLabel,
                    isExplicit = albumExplicit,
                    description = albumDto.overview ?: "",
                    imageUrl = coverUrl,
                    releaseDateText = releaseDateText,
                    summaryText = summaryText,
                    copyrightText = copyrightText,
                    tracks = tracks,
                    isFavorite = albumDto.userData?.isFavorite == true,
                    isEssential = resolveIsEssential(albumDto.tags, albumDto.id),
                    musicVideos = albumMusicVideos,
                    moreByArtist = moreByArtist
                )
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching album details", e)
                null
            }
        }
    /** Cover picked on this device. Preferred over the server image, which may be an auto collage. */
    private fun localCoverUrl(playlistId: UUID): String? {
        val ctx = appContext ?: return null
        val dir = java.io.File(ctx.filesDir, "playlist_covers")
        val file = dir.listFiles { f -> f.name.startsWith("$playlistId") && f.length() > 0L }
            ?.maxByOrNull { it.lastModified() }
            ?: return null
        return android.net.Uri.fromFile(file).toString()
    }

    suspend fun getPlaylists(forceNetwork: Boolean = false): List<JellyfinPlaylist> =
        withContext(Dispatchers.IO) {
            if (!forceNetwork && LibrarySyncManager.isReady()) {
                val cached = LibrarySyncManager.dao().getAllPlaylistsOnce()
                if (cached.isNotEmpty()) {
                    return@withContext cached.mapNotNull { entity ->
                        runCatching {
                            JellyfinPlaylist(
                                id = UUID.fromString(entity.id),
                                title = entity.title,
                                songCount = entity.songCount,
                                imageUrl = localCoverUrl(UUID.fromString(entity.id)) ?: entity.imageUrl
                            )
                        }.getOrNull()
                    }
                }
            }

            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,ChildCount,Tags",
                        "SortBy" to ItemSortBy.SORT_NAME.serialName,
                        "SortOrder" to SortOrder.ASCENDING.serialName
                    )
                ).content

                result.items
                    .filterNot { isHomeOnlyPlaylist(it.tags) }
                    .map { item ->
                        val primaryTag = item.imageTags?.get(ImageType.PRIMARY)
                        val coverUrl = if (primaryTag != null) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?tag=$primaryTag&api_key=$token"
                        } else if (!item.imageTags.isNullOrEmpty()) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                        } else {
                            null
                        }

                        JellyfinPlaylist(
                            id = item.id,
                            title = item.name ?: "Untitled Playlist",
                            songCount = item.childCount ?: 0,
                            imageUrl = localCoverUrl(item.id) ?: coverUrl
                        )
                    }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching playlists", e)
                emptyList()
            }
        }

    suspend fun getPlaylistDetails(
        playlistId: UUID,
        forceNetwork: Boolean = false
    ): JellyfinPlaylistDetail? {
        if (!forceNetwork) {
            val snap = LocalSnapshotCache.getOrFetch<JellyfinPlaylistDetail>(
                key = "playlist_detail_v3_$playlistId",
                forceNetwork = false
            ) { null }
            if (snap != null) return snap

            if (LibrarySyncManager.isReady()) {
                val dao = LibrarySyncManager.dao()
                val plIdStr = playlistId.toString()
                val plEntity = dao.getAllPlaylistsOnce().firstOrNull { it.id.equals(plIdStr, ignoreCase = true) }
                val links = dao.getPlaylistTrackLinksOnce(plIdStr)
                if (plEntity != null && links.isNotEmpty()) {
                    val tracksById = dao.getAllTracksOnce().associateBy { it.id.lowercase() }
                    val tracks = links.mapNotNull { link ->
                        val t = tracksById[link.trackId.lowercase()] ?: return@mapNotNull null
                        runCatching {
                            PlayingTrack(
                                id = UUID.fromString(t.id),
                                title = t.title,
                                artist = t.artist,
                                albumTitle = t.albumTitle,
                                albumId = t.albumId.takeIf { it.isNotBlank() }?.let { UUID.fromString(it) },
                                discNumber = t.discNumber,
                                trackNumber = t.trackNumber,
                                imageUrl = t.imageUrl,
                                isLossless = t.isLossless,
                                losslessLabel = t.losslessLabel,
                                isExplicit = t.isExplicit
                            )
                        }.getOrNull()
                    }
                    if (tracks.isNotEmpty()) {
                        val totalSecs = links.sumOf { (tracksById[it.trackId.lowercase()]?.durationTicks ?: 0L) / 10_000_000L }
                        val countLabel = "${tracks.size} ${if (tracks.size == 1) "song" else "songs"}"
                        val summary = if (totalSecs > 0L) "$countLabel, ${formatAlbumRuntime(totalSecs)}" else countLabel
                        val lastUpdated = if (plEntity.lastUpdatedEpoch > 0L) {
                            formatRelativeUpdatedTime(
                                java.time.LocalDateTime.ofInstant(
                                    java.time.Instant.ofEpochMilli(plEntity.lastUpdatedEpoch),
                                    java.time.ZoneOffset.UTC
                                )
                            )
                        } else "Just Updated"

                        return JellyfinPlaylistDetail(
                            id = playlistId,
                            title = plEntity.title,
                            imageUrl = localCoverUrl(playlistId) ?: plEntity.imageUrl ?: tracks.firstOrNull()?.imageUrl,
                            summaryText = summary,
                            lastUpdatedText = lastUpdated,
                            overview = plEntity.overview,
                            isFavorite = plEntity.isFavorite || isTrackFavorite(playlistId),
                            tracks = tracks
                        )
                    }
                }
            }
        }
        return LocalSnapshotCache.getOrFetch(
            key = "playlist_detail_v3_$playlistId",
            forceNetwork = forceNetwork
        ) {
            fetchPlaylistDetailsFromNetwork(playlistId)
        }
    }

    private suspend fun fetchPlaylistDetailsFromNetwork(
        playlistId: UUID
    ): JellyfinPlaylistDetail? =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""

            try {
                val (playlistDto, tracksResult) = coroutineScope {
                    val playlistDeferred = async {
                        currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                            pathTemplate = "/Items/$playlistId",
                            queryParameters = mapOf(
                                "userId" to currentUserId.toString(),
                                "EnableUserData" to "true",
                                "Fields" to "Overview,DateLastMediaAdded,DateCreated,UserData"
                            )
                        ).content
                    }


                    val tracksDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Playlists/$playlistId/Items",
                            queryParameters = mapOf(
                                "UserId" to currentUserId.toString(),
                                "Fields" to "Tags,OfficialRating,PrimaryImageAspectRatio,DateCreated"
                            )
                        ).content
                    }

                    playlistDeferred.await() to tracksDeferred.await()
                }

                val localTrackQuality = if (LibrarySyncManager.isReady()) {
                    LibrarySyncManager.dao().getAllTracksOnce()
                        .associateBy { it.id.lowercase() }
                } else emptyMap()

                val playableTracks = tracksResult.items.map { item ->
                    val cachedTrack = localTrackQuality[item.id.toString().lowercase()]
                    val trackExplicit = resolveIsExplicit(item) || (cachedTrack?.isExplicit == true)
                    val artId = item.albumId ?: item.id
                    val artUrl = "${currentApi.baseUrl}/Items/$artId/Images/Primary?api_key=$token"

                    PlayingTrack(
                        id = item.id,
                        title = item.name ?: "Unknown Track",
                        artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                        albumTitle = item.album ?: playlistDto.name ?: "Playlist",
                        albumId = item.albumId,
                        imageUrl = artUrl,
                        isLossless = cachedTrack?.isLossless ?: false,
                        losslessLabel = cachedTrack?.losslessLabel,
                        isExplicit = trackExplicit
                    )
                }

                val primaryTag = playlistDto.imageTags?.get(ImageType.PRIMARY)
                val coverUrl = when {
                    primaryTag != null ->
                        "${currentApi.baseUrl}/Items/${playlistDto.id}/Images/Primary?tag=$primaryTag&api_key=$token"
                    !playlistDto.imageTags.isNullOrEmpty() ->
                        "${currentApi.baseUrl}/Items/${playlistDto.id}/Images/Primary?api_key=$token"
                    else ->
                        playableTracks.firstOrNull()?.imageUrl
                }

                val totalSeconds = tracksResult.items.sumOf { (it.runTimeTicks ?: 0L) / 10_000_000L }
                val countLabel = "${playableTracks.size} ${if (playableTracks.size == 1) "song" else "songs"}"
                val summary = if (totalSeconds > 0L) "$countLabel, ${formatAlbumRuntime(totalSeconds)}" else countLabel

                val localUpdatedMs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    ?.getLong("playlist_updated_$playlistId", 0L) ?: 0L

                val serverModifiedMs = runCatching {
                    val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@runCatching 0L
                    val conn = (java.net.URL("$baseUrl/Items/$playlistId?userId=$currentUserId").openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = "GET"
                        setRequestProperty("Authorization", buildMediaBrowserAuthHeader(token))
                        setRequestProperty("Accept", "application/json")
                        connectTimeout = 4000
                        readTimeout = 4000
                    }
                    val body = if (conn.responseCode in 200..299) {
                        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } else null
                    conn.disconnect()

                    if (!body.isNullOrBlank()) {
                        val json = org.json.JSONObject(body)
                        val rawDate = json.optString("DateModified")
                            .ifBlank { json.optString("DateLastSaved") }
                            .ifBlank { json.optString("DateCreated") }
                        if (rawDate.isNotBlank()) {
                            java.time.Instant.parse(rawDate).toEpochMilli()
                        } else 0L
                    } else 0L
                }.getOrDefault(0L)

                val dtoFallbackMs = (playlistDto.dateLastMediaAdded ?: playlistDto.dateCreated)
                    ?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L

                val bestUpdatedMs = maxOf(localUpdatedMs, serverModifiedMs, dtoFallbackMs)

                val lastUpdatedText = if (bestUpdatedMs > 0L) {
                    formatRelativeUpdatedTime(
                        java.time.LocalDateTime.ofInstant(
                            java.time.Instant.ofEpochMilli(bestUpdatedMs),
                            java.time.ZoneOffset.UTC
                        )
                    )
                } else {
                    "Just Updated"
                }

                val isFav = playlistDto.userData?.isFavorite == true
                setLocalFavorite(playlistDto.id, isFav)

                JellyfinPlaylistDetail(
                    id = playlistDto.id,
                    title = playlistDto.name ?: "Playlist",
                    imageUrl = localCoverUrl(playlistDto.id) ?: coverUrl,
                    summaryText = summary,
                    lastUpdatedText = lastUpdatedText,
                    overview = SmartPlaylistSerializer.stripMetadata(playlistDto.overview),
                    isFavorite = isFav,
                    tracks = playableTracks
                )

            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching playlist details", e)
                null
            }
        }
    suspend fun getAllSongs(
        limit: Int? = null,
        recentlyAdded: Boolean = false,
        forceNetwork: Boolean = false
    ): List<PlayingTrack> =
        withContext(Dispatchers.IO) {
            if (!forceNetwork && LibrarySyncManager.isReady()) {
                val cached = LibrarySyncManager.dao().getAllTracksOnce()
                if (cached.isNotEmpty()) {
                    val mapped = cached.mapNotNull { entity ->
                        runCatching {
                            PlayingTrack(
                                id = UUID.fromString(entity.id),
                                title = entity.title,
                                artist = entity.artist,
                                albumTitle = entity.albumTitle,
                                albumId = entity.albumId.takeIf { it.isNotBlank() }?.let { UUID.fromString(it) },
                                discNumber = entity.discNumber,
                                trackNumber = entity.trackNumber,
                                imageUrl = entity.imageUrl,
                                isLossless = entity.isLossless,
                                losslessLabel = entity.losslessLabel,
                                isExplicit = entity.isExplicit
                            )
                        }.getOrNull()
                    }
                    return@withContext if (limit != null) mapped.take(limit) else mapped
                }
            }

            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val allSongs = mutableListOf<PlayingTrack>()
                var startIndex = 0
                val pageSize = limit ?: 300

                while (true) {
                    val result = currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                            "Recursive" to "true",
                            "Fields" to "MediaSources,OfficialRating,PrimaryImageAspectRatio",
                            "SortBy" to if (recentlyAdded) ItemSortBy.DATE_CREATED.serialName else ItemSortBy.SORT_NAME.serialName,
                            "SortOrder" to if (recentlyAdded) SortOrder.DESCENDING.serialName else SortOrder.ASCENDING.serialName,
                            "StartIndex" to startIndex.toString(),
                            "Limit" to pageSize.toString(),
                            "EnableTotalRecordCount" to "true"
                        )
                    ).content

                    val mapped = result.items.map { item ->
                        val source = item.mediaSources?.firstOrNull()
                        val audioStream = source?.mediaStreams?.firstOrNull {
                            it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                        }
                        val (lossless, qualityLabel) = formatAudioQuality(
                            container = source?.container,
                            codec = audioStream?.codec,
                            profile = audioStream?.profile,
                            channelLayout = audioStream?.channelLayout,
                            channels = audioStream?.channels,
                            bitDepth = audioStream?.bitDepth,
                            sampleRate = audioStream?.sampleRate,
                            bitRate = audioStream?.bitRate
                        )
                        val trackExplicit = resolveIsExplicit(item)

                        val artUrl = item.albumId?.let { albumId ->
                            "${currentApi.baseUrl}/Items/$albumId/Images/Primary?api_key=$token"
                        }

                        PlayingTrack(
                            id = item.id,
                            title = item.name ?: "Unknown Track",
                            artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                            albumTitle = item.album ?: "Single",
                            albumId = item.albumId,
                            discNumber = item.parentIndexNumber ?: 1,
                            trackNumber = item.indexNumber ?: 1,
                            imageUrl = artUrl,
                            isLossless = lossless,
                            losslessLabel = qualityLabel,
                            isExplicit = trackExplicit
                        )
                    }

                    allSongs.addAll(mapped)

                    val totalCount = result.totalRecordCount
                    if (limit != null || mapped.isEmpty() || (totalCount > 0 && allSongs.size >= totalCount)) {
                        break
                    }
                    startIndex += mapped.size

                }

                allSongs
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching all songs", e)
                emptyList()
            }
        }
    suspend fun getMusicGenres(
        forceNetwork: Boolean = false
    ): List<JellyfinGenreCard> {
        if (!forceNetwork && LibrarySyncManager.isReady()) {
            val dao = LibrarySyncManager.dao()
            val localAlbums = dao.getAllAlbumsOnce()
            val localPlaylists = dao.getAllPlaylistsOnce()
            if (localAlbums.isNotEmpty() || localPlaylists.isNotEmpty()) {
                val genreToImage = linkedMapOf<String, String?>()
                val canonicalNames = linkedMapOf<String, String>()

                for (alb in localAlbums) {
                    val gs = alb.genresText.split("||").map { it.trim() }.filter { it.isNotEmpty() }
                    for (g in gs) {
                        val key = g.lowercase()
                        if (key !in canonicalNames) {
                            canonicalNames[key] = g
                            genreToImage[key] = alb.imageUrl
                        } else if (genreToImage[key] == null && alb.imageUrl != null) {
                            genreToImage[key] = alb.imageUrl
                        }
                    }
                }
                for (pl in localPlaylists) {
                    val plTags = pl.tagsText.split("||").filter { it.isNotBlank() }
                    val gs = extractTagGenres(plTags)
                    for (g in gs) {
                        val key = g.lowercase()
                        if (key !in canonicalNames) {
                            canonicalNames[key] = g
                            genreToImage[key] = pl.imageUrl
                        } else if (genreToImage[key] == null && pl.imageUrl != null) {
                            genreToImage[key] = pl.imageUrl
                        }
                    }
                }

                if (canonicalNames.isNotEmpty()) {
                    return canonicalNames.keys
                        .sortedBy { canonicalNames[it]!!.lowercase() }
                        .map { key ->
                            JellyfinGenreCard(
                                id = UUID.nameUUIDFromBytes("genre:$key".toByteArray()),
                                name = canonicalNames[key]!!,
                                imageUrl = genreToImage[key]
                            )
                        }
                }
            }
        }
        return LocalSnapshotCache.getOrFetch(
            key = "music_genres",
            forceNetwork = forceNetwork
        ) {
            fetchMusicGenresFromNetwork()
        } ?: emptyList()
    }

    private suspend fun fetchMusicGenresFromNetwork(): List<JellyfinGenreCard> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val taggedItemsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to "${BaseItemKind.MUSIC_ALBUM.serialName},${BaseItemKind.PLAYLIST.serialName}",
                        "Recursive" to "true",
                        "Fields" to "Tags,PrimaryImageAspectRatio",
                        "EnableTotalRecordCount" to "false",
                        "Limit" to "1000"
                    )
                ).content

                val genreToImage = linkedMapOf<String, String?>()
                val canonicalNames = linkedMapOf<String, String>()

                for (item in taggedItemsRes.items) {
                    val tagGenres = extractTagGenres(item.tags)
                    if (tagGenres.isEmpty()) continue
                    val imgUrl = if (!item.imageTags.isNullOrEmpty()) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                    } else null

                    for (g in tagGenres) {
                        val key = g.lowercase()
                        if (key !in canonicalNames) {
                            canonicalNames[key] = g
                            genreToImage[key] = imgUrl
                        } else if (genreToImage[key] == null && imgUrl != null) {
                            genreToImage[key] = imgUrl
                        }
                    }
                }

                if (canonicalNames.isNotEmpty()) {
                    return@withContext canonicalNames.keys
                        .sortedBy { canonicalNames[it]!!.lowercase() }
                        .map { key ->
                            val displayName = canonicalNames[key]!!
                            JellyfinGenreCard(
                                id = UUID.nameUUIDFromBytes("genre:$key".toByteArray()),
                                name = displayName,
                                imageUrl = genreToImage[key]
                            )
                        }
                }

                // Fallback to Jellyfin's built-in /MusicGenres if no GENRE: tags exist
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/MusicGenres",
                    queryParameters = mapOf(
                        "UserId" to currentUserId.toString(),
                        "SortBy" to ItemSortBy.SORT_NAME.serialName,
                        "SortOrder" to SortOrder.ASCENDING.serialName
                    )
                ).content

                result.items.map { item ->
                    val hasImage = !item.imageTags.isNullOrEmpty()
                    val imgUrl = if (hasImage) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                    } else {
                        null
                    }
                    JellyfinGenreCard(
                        id = item.id,
                        name = item.name ?: "Genre",
                        imageUrl = imgUrl
                    )
                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching music genres", e)
                emptyList()
            }
        }

    suspend fun searchLibrary(query: String, genreFilter: String? = null): JellyfinSearchResults =
        withContext(Dispatchers.IO) {
            val cleanQuery = query.trim()
            if (cleanQuery.isBlank() && genreFilter.isNullOrBlank()) {
                return@withContext JellyfinSearchResults(emptyList(), emptyList(), emptyList(), emptyList())
            }

            // 1. Instant Local Room SQLite Search when typing without a genre filter
            if (genreFilter.isNullOrBlank() && cleanQuery.isNotBlank() && LibrarySyncManager.isReady()) {
                val dao = LibrarySyncManager.dao()
                val hasLocalData = dao.getAllAlbumsOnce().isNotEmpty() || dao.getAllTracksOnce().isNotEmpty()

                if (hasLocalData) {
                    val localArtists = dao.searchArtistsLocal(cleanQuery).mapNotNull { entity ->
                        runCatching {
                            JellyfinArtist(
                                id = UUID.fromString(entity.id),
                                name = entity.name,
                                imageUrl = entity.imageUrl
                            )
                        }.getOrNull()
                    }

                    val localAlbums = dao.searchAlbumsLocal(cleanQuery).mapNotNull { entity ->
                        runCatching {
                            JellyfinAlbum(
                                id = UUID.fromString(entity.id),
                                title = entity.title,
                                artist = entity.artistName,
                                imageUrl = entity.imageUrl,
                                isFavorite = entity.isFavorite,
                                isExplicit = entity.isExplicit
                            )
                        }.getOrNull()
                    }

                    val localSongs = dao.searchTracksLocal(cleanQuery).mapNotNull { entity ->
                        runCatching {
                            PlayingTrack(
                                id = UUID.fromString(entity.id),
                                title = entity.title,
                                artist = entity.artist,
                                albumTitle = entity.albumTitle,
                                albumId = entity.albumId.takeIf { it.isNotBlank() }?.let { UUID.fromString(it) },
                                discNumber = entity.discNumber,
                                trackNumber = entity.trackNumber,
                                imageUrl = entity.imageUrl,
                                isLossless = entity.isLossless,
                                losslessLabel = entity.losslessLabel,
                                isExplicit = entity.isExplicit
                            )
                        }.getOrNull()
                    }

                    val localPlaylists = dao.searchPlaylistsLocal(cleanQuery).mapNotNull { entity ->
                        runCatching {
                            val pid = UUID.fromString(entity.id)
                            JellyfinPlaylist(
                                id = pid,
                                title = entity.title,
                                songCount = entity.songCount,
                                imageUrl = localCoverUrl(pid) ?: entity.imageUrl
                            )
                        }.getOrNull()
                    }

                    return@withContext JellyfinSearchResults(
                        albums = localAlbums,
                        songs = localSongs,
                        playlists = localPlaylists,
                        artists = localArtists
                    )
                }
            }

            // 2. Network Fallback
            val currentApi = api ?: return@withContext JellyfinSearchResults(emptyList(), emptyList(), emptyList())
            val currentUserId = userId ?: return@withContext JellyfinSearchResults(emptyList(), emptyList(), emptyList())
            val token = currentApi.accessToken ?: ""

            try {
                val baseParams = buildMap {
                    put("Recursive", "true")
                    put("Fields", "MediaSources,Tags,PrimaryImageAspectRatio,OfficialRating,ChildCount")
                    put("Limit", "30")
                    if (cleanQuery.isNotBlank()) put("SearchTerm", cleanQuery)
                    if (!genreFilter.isNullOrBlank()) put("Genres", genreFilter)
                }

                // 1. Search Albums
                val albumsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = baseParams + ("IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName)
                ).content

                val albums = albumsRes.items.map { item ->
                    val hasImage = !item.imageTags.isNullOrEmpty()
                    JellyfinAlbum(
                        id = item.id,
                        title = item.name ?: "Unknown Album",
                        artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                        imageUrl = if (hasImage) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                    )
                }

                // 2. Search Songs
                val songsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = baseParams + ("IncludeItemTypes" to BaseItemKind.AUDIO.serialName)
                ).content

                val songs = songsRes.items.map { item ->
                    val source = item.mediaSources?.firstOrNull()
                    val audioStream = source?.mediaStreams?.firstOrNull {
                        it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                    }
                    val (lossless, qualityLabel) = formatAudioQuality(
                        container = source?.container,
                        codec = audioStream?.codec,
                        profile = audioStream?.profile,
                        channelLayout = audioStream?.channelLayout,
                        channels = audioStream?.channels,
                        bitDepth = audioStream?.bitDepth,
                        sampleRate = audioStream?.sampleRate,
                        bitRate = audioStream?.bitRate
                    )

                    val trackExplicit = resolveIsExplicit(item)
                    val artId = item.albumId ?: item.id
                    val artUrl = "${currentApi.baseUrl}/Items/$artId/Images/Primary?api_key=$token"

                    PlayingTrack(
                        id = item.id,
                        title = item.name ?: "Unknown Track",
                        artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                        albumTitle = item.album ?: "Single",
                        imageUrl = artUrl,
                        isLossless = lossless,
                        losslessLabel = qualityLabel,
                        isExplicit = trackExplicit
                    )
                }

                // 3. Search Playlists (only when typing a text search)
                val playlists = if (cleanQuery.isNotBlank()) {
                    val plRes = currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = baseParams + ("IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName)
                    ).content

                    plRes.items
                        .filterNot { isHomeOnlyPlaylist(it.tags) }
                        .map { item ->
                            val hasImage = !item.imageTags.isNullOrEmpty()
                            JellyfinPlaylist(
                                id = item.id,
                                title = item.name ?: "Playlist",
                                songCount = item.childCount ?: 0,
                                imageUrl = if (hasImage) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                            )
                        }
                } else {
                    emptyList()
                }

                // 4. Search Album Artists
                val artists = if (cleanQuery.isNotBlank()) {
                    getArtists().filter { artist ->
                        artist.name.contains(cleanQuery, ignoreCase = true)
                    }.take(15)
                } else {
                    emptyList()
                }

                JellyfinSearchResults(
                    albums = albums,
                    songs = songs,
                    playlists = playlists,
                    artists = artists
                )

            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error searching library", e)
                JellyfinSearchResults(emptyList(), emptyList(), emptyList())
            }
        }

    suspend fun getArtists(forceNetwork: Boolean = false): List<JellyfinArtist> =
        withContext(Dispatchers.IO) {
            if (!forceNetwork && LibrarySyncManager.isReady()) {
                val cached = LibrarySyncManager.dao().getAllArtistsOnce()
                if (cached.isNotEmpty()) {
                    return@withContext cached.mapNotNull { entity ->
                        runCatching {
                            JellyfinArtist(
                                id = UUID.fromString(entity.id),
                                name = entity.name,
                                imageUrl = entity.imageUrl
                            )
                        }.getOrNull()
                    }
                }
            }

            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val allArtists = mutableListOf<JellyfinArtist>()
                var startIndex = 0
                val pageSize = 200

                while (true) {
                    val result = currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Artists/AlbumArtists",
                        queryParameters = mapOf(
                            "UserId" to currentUserId.toString(),
                            "Fields" to "PrimaryImageAspectRatio,SortName,OfficialRating",
                            "SortBy" to ItemSortBy.SORT_NAME.serialName,
                            "SortOrder" to SortOrder.ASCENDING.serialName,
                            "StartIndex" to startIndex.toString(),
                            "Limit" to pageSize.toString(),
                            "EnableTotalRecordCount" to "true"
                        )
                    ).content

                    val mapped = result.items.map { item ->
                        val hasImage = !item.imageTags.isNullOrEmpty()
                        val photoUrl = if (hasImage) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                        } else {
                            null
                        }

                        JellyfinArtist(
                            id = item.id,
                            name = item.name ?: "Unknown Artist",
                            imageUrl = photoUrl
                        )
                    }

                    allArtists.addAll(mapped)

                    val totalCount = result.totalRecordCount
                    if (mapped.isEmpty() || (totalCount > 0 && allArtists.size >= totalCount)) {
                        break
                    }
                    startIndex += mapped.size
                }

                allArtists
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching artists", e)
                emptyList()
            }
        }

    suspend fun getInstantLocalArtistDetail(
        artistId: UUID?,
        artistName: String
    ): JellyfinArtistDetail? = withContext(Dispatchers.IO) {
        if (!LibrarySyncManager.isReady()) return@withContext null
        val dao = LibrarySyncManager.dao()
        val cleanName = artistName.trim()
        if (cleanName.isEmpty()) return@withContext null

        val cachedArtist = dao.getAllArtistsOnce().firstOrNull {
            (artistId != null && it.id.equals(artistId.toString(), ignoreCase = true)) ||
                    it.name.equals(cleanName, ignoreCase = true)
        }
        val resolvedName = cachedArtist?.name ?: cleanName
        val resolvedUuid = runCatching {
            UUID.fromString(cachedArtist?.id ?: artistId?.toString() ?: "")
        }.getOrElse { artistId ?: UUID.randomUUID() }

        val localAlbums = dao.getAlbumsByArtistLocal(resolvedName)
            .filter {
                it.artistName.equals(resolvedName, ignoreCase = true) ||
                        it.artistName.contains(resolvedName, ignoreCase = true)
            }
            .sortedWith(compareByDescending<AlbumEntity> { it.premiereDateEpoch }.thenByDescending { it.productionYear })
            .mapNotNull { entity ->
                runCatching {
                    val uid = UUID.fromString(entity.id)
                    val cat = runCatching { ReleaseCategory.valueOf(entity.releaseCategory) }.getOrDefault(ReleaseCategory.ALBUM)
                    JellyfinAlbum(
                        id = uid,
                        title = entity.title,
                        artist = entity.productionYear.takeIf { it > 0 }?.toString() ?: entity.artistName,
                        imageUrl = entity.imageUrl,
                        isFavorite = entity.isFavorite,
                        isEssential = isAlbumEssentialOverride(uid, entity.isEssential),
                        isExplicit = entity.isExplicit,
                        overview = entity.description,
                        releaseCategory = cat
                    )
                }.getOrNull()
            }

        fun extractRank(tagsText: String): Int {
            val tag = tagsText.split("||").firstOrNull { it.startsWith("TopTracks:", ignoreCase = true) } ?: return Int.MAX_VALUE
            return tag.substringAfter(":").trim().toIntOrNull() ?: Int.MAX_VALUE
        }

        val localTracks = dao.getTracksByArtistLocal(resolvedName)
            .filter { track ->
                track.artist.split(",", "&").any { it.trim().equals(resolvedName, ignoreCase = true) } ||
                        track.artist.equals(resolvedName, ignoreCase = true)
            }
            .sortedWith(compareBy({ extractRank(it.tagsText) }, { -it.playCount }, { it.title.lowercase() }))
            .take(25)
            .mapNotNull { entity ->
                runCatching {
                    val albYear = if (entity.year > 0) "${entity.albumTitle} \u00B7 ${entity.year}" else entity.albumTitle
                    JellyfinArtistSong(
                        id = UUID.fromString(entity.id),
                        title = entity.title,
                        artist = entity.artist,
                        albumTitle = entity.albumTitle,
                        albumAndYear = albYear,
                        imageUrl = entity.imageUrl,
                        isLossless = entity.isLossless,
                        losslessLabel = entity.losslessLabel,
                        isExplicit = entity.isExplicit
                    )
                }.getOrNull()
            }

        if (cachedArtist == null && localAlbums.isEmpty() && localTracks.isEmpty()) {
            return@withContext null
        }

        val artistGenres = cachedArtist?.genresText?.split("||")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

        JellyfinArtistDetail(
            id = resolvedUuid,
            name = resolvedName,
            heroImageUrl = cachedArtist?.heroImageUrl ?: cachedArtist?.imageUrl ?: localAlbums.firstOrNull()?.imageUrl,
            logoImageUrl = cachedArtist?.logoImageUrl,
            bio = cachedArtist?.bio.orEmpty(),
            genres = artistGenres,
            originLocation = cachedArtist?.originLocation,
            birthDateText = cachedArtist?.birthDateText,
            isFavorite = (cachedArtist?.isFavorite == true) || isTrackFavorite(resolvedUuid),
            topSongs = localTracks,
            albums = localAlbums
        )
    }

    private suspend fun fetchArtistDetailsFromNetwork(
        artistId: UUID?,
        artistName: String
    ): JellyfinArtistDetail? =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""

            try {
                // Resolve ID first ONLY when artistId wasn't passed; otherwise fire ALL 7 requests in 1 single parallel wave
                val resolvedId = artistId ?: run {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "userId" to currentUserId.toString(),
                            "SearchTerm" to artistName,
                            "IncludeItemTypes" to BaseItemKind.MUSIC_ARTIST.serialName,
                            "Recursive" to "true",
                            "Limit" to "1"
                        )
                    ).content.items.firstOrNull()?.id ?: return@withContext null
                }

                coroutineScope {
                    val artistDeferred = async {
                        currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                            pathTemplate = "/Items/$resolvedId",
                            queryParameters = mapOf("userId" to currentUserId.toString())
                        ).content
                    }

                    val albumsDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "UserId" to currentUserId.toString(),
                                "AlbumArtistIds" to resolvedId.toString(),
                                "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                                "Recursive" to "true",
                                "EnableUserData" to "true",
                                "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,PremiereDate,UserData,Tags,Overview,Genres",
                                "SortBy" to "PremiereDate,ProductionYear,SortName",
                                "SortOrder" to "Descending"
                            )
                        ).content.items
                    }

                    val topSongsDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "AlbumArtistIds" to resolvedId.toString(),
                                "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                                "Recursive" to "true",
                                "Fields" to "Tags,OfficialRating,ProductionYear",
                                "SortBy" to "PlayCount,SortName",
                                "SortOrder" to "Descending",
                                "Limit" to "300"
                            )
                        ).content.items
                    }

                    val featuredTracksDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "UserId" to currentUserId.toString(),
                                "ArtistIds" to resolvedId.toString(),
                                "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                                "Recursive" to "true",
                                "Fields" to "OfficialRating,ProductionYear",
                                "Limit" to "40"
                            )
                        ).content.items
                    }

                    val videosDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "UserId" to currentUserId.toString(),
                                "ArtistIds" to resolvedId.toString(),
                                "IncludeItemTypes" to BaseItemKind.MUSIC_VIDEO.serialName,
                                "Recursive" to "true",
                                "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Tags",
                                "SortBy" to "ProductionYear,SortName",
                                "SortOrder" to "Descending",
                                "Limit" to "15"
                            )
                        ).content.items
                    }

                    val playlistsDeferred = async {
                        val cleanArtist = artistName.trim()
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "UserId" to currentUserId.toString(),
                                "Tags" to "ARTIST: $cleanArtist|ARTIST:$cleanArtist",
                                "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                                "Recursive" to "true",
                                "Fields" to "PrimaryImageAspectRatio,OfficialRating,ChildCount,Tags",
                                "Limit" to "25"
                            )
                        ).content.items
                    }

                    val similarDeferred = async {
                        runCatching {
                            currentApi.get<BaseItemDtoQueryResult>(
                                pathTemplate = "/Artists/$resolvedId/Similar",
                                queryParameters = mapOf(
                                    "UserId" to currentUserId.toString(),
                                    "Fields" to "PrimaryImageAspectRatio",
                                    "Limit" to "15"
                                )
                            ).content.items
                        }.getOrDefault(emptyList())
                    }

                    val artistDto = artistDeferred.await()
                    val resolvedName = (artistDto.name ?: artistName).trim()
                    val albumItems = albumsDeferred.await()
                    val songItems = topSongsDeferred.await()
                    val featuredTrackItems = featuredTracksDeferred.await()
                    val videoItems = videosDeferred.await()
                    val playlistItems = playlistsDeferred.await()
                    val similarItems = similarDeferred.await()
                    val trackTagsByAlbumId = songItems
                        .filter { it.albumId != null && !it.tags.isNullOrEmpty() }
                        .groupBy { it.albumId!! }
                        .mapValues { (_, tracks) -> tracks.flatMap { it.tags.orEmpty() } }

                    val albums = albumItems.map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        val yearSuffix = item.productionYear?.toString() ?: ""
                        val tags = (item.tags.orEmpty() + trackTagsByAlbumId[item.id].orEmpty()).distinct()
                        val category = resolveReleaseCategory(tags)

                        JellyfinAlbum(
                            id = item.id,
                            title = item.name ?: "Unknown Album",
                            artist = yearSuffix.ifEmpty { item.albumArtist ?: resolvedName },
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isFavorite = item.userData?.isFavorite == true,
                            isEssential = resolveIsEssential(tags, item.id),
                            isExplicit = resolveIsExplicit(item),
                            overview = item.overview ?: "",
                            releaseCategory = category
                        )
                    }

                    fun topTrackRank(tags: List<String>?): Int {
                        val rankTag = tags?.firstOrNull {
                            it.startsWith("TopTracks:", ignoreCase = true)
                        } ?: return Int.MAX_VALUE
                        return rankTag.substringAfter(":").trim().toIntOrNull() ?: Int.MAX_VALUE
                    }

                    val topSongs = songItems
                        .asSequence()
                        .filter { item ->
                            item.albumArtists?.any { it.id == resolvedId || it.name.equals(resolvedName, ignoreCase = true) } == true ||
                                    item.albumArtist.equals(resolvedName, ignoreCase = true) ||
                                    item.albumArtist?.split(",", "&", ";")?.any { it.trim().equals(resolvedName, ignoreCase = true) } == true
                        }
                        .withIndex()
                        .sortedWith(
                            compareBy(
                                { topTrackRank(it.value.tags) },
                                { it.index }
                            )
                        )
                        .map { it.value }
                        .take(25)
                        .map { item ->
                            val albumName = item.album ?: "Single"
                            val yearStr = item.productionYear?.toString()
                            val albumAndYear = if (yearStr != null) "$albumName · $yearStr" else albumName
                            val artItemId = item.albumId ?: item.id
                            JellyfinArtistSong(
                                id = item.id,
                                title = item.name ?: "Unknown Track",
                                artist = item.artists?.joinToString(", ") ?: resolvedName,
                                albumTitle = albumName,
                                albumAndYear = albumAndYear,
                                imageUrl = "${currentApi.baseUrl}/Items/$artItemId/Images/Primary?api_key=$token",
                                isLossless = false,
                                losslessLabel = null,
                                isExplicit = resolveIsExplicit(item)
                            )
                        }
                        .toList()
                    val primaryAlbumIds = albums.map { it.id }.toSet()
                    val appearsOnAlbums = featuredTrackItems
                        .filter { it.albumId != null && it.albumId !in primaryAlbumIds }
                        .distinctBy { it.albumId }
                        .take(15)
                        .map { track ->
                            val albId = track.albumId!!
                            JellyfinAlbum(
                                id = albId,
                                title = track.album ?: "Unknown Album",
                                artist = track.albumArtist ?: track.artists?.firstOrNull() ?: "Various Artists",
                                imageUrl = "${currentApi.baseUrl}/Items/$albId/Images/Primary?api_key=$token",
                                isExplicit = resolveIsExplicit(track)
                            )
                        }
                    val musicVideos = videoItems.map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        JellyfinMusicVideo(
                            id = item.id,
                            title = item.name ?: "Music Video",
                            artist = item.artists?.joinToString(" & ") ?: resolvedName,
                            year = item.productionYear?.toString() ?: "",
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isExplicit = resolveIsExplicit(item)
                        )
                    }
                    val artistPlaylists = playlistItems
                        .filterNot { isHomeOnlyPlaylist(it.tags) }
                        .filter { item ->
                            item.tags?.any { tag ->
                                tag.startsWith("ARTIST:", ignoreCase = true) &&
                                        tag.substringAfter(':').trim().equals(resolvedName, ignoreCase = true)
                            } == true
                        }
                        .take(10)
                        .map { item ->
                            val hasImg = !item.imageTags.isNullOrEmpty()
                            JellyfinPlaylist(
                                id = item.id,
                                title = item.name ?: "Playlist",
                                songCount = item.childCount ?: 0,
                                imageUrl = localCoverUrl(item.id)
                                    ?: if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                            )
                        }
                    val cachedArtistIds = if (LibrarySyncManager.isReady()) {
                        LibrarySyncManager.dao().getAllArtistsOnce().map { it.id.lowercase() }.toSet()
                    } else emptySet()
                    val filteredSimilar = similarItems
                        .filter {
                            it.id != resolvedId &&
                                    (cachedArtistIds.isEmpty() || it.id.toString().lowercase() in cachedArtistIds)
                        }
                        .distinctBy { it.name?.lowercase() ?: it.id.toString() }
                        .take(12)
                        .map { item ->
                            val hasImg = !item.imageTags.isNullOrEmpty()
                            JellyfinArtist(
                                id = item.id,
                                name = item.name ?: "Artist",
                                imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                            )
                        }
                    val heroUrl = when {
                        !artistDto.backdropImageTags.isNullOrEmpty() ->
                            "${currentApi.baseUrl}/Items/$resolvedId/Images/Backdrop/0?api_key=$token"
                        !artistDto.imageTags.isNullOrEmpty() ->
                            "${currentApi.baseUrl}/Items/$resolvedId/Images/Primary?api_key=$token"
                        else -> null
                    }
                    val logoTag = artistDto.imageTags?.get(ImageType.LOGO)
                    val logoUrl = if (logoTag != null) {
                        "${currentApi.baseUrl}/Items/$resolvedId/Images/Logo?tag=$logoTag&api_key=$token"
                    } else null
                    val birthDateText = artistDto.premiereDate?.let { dt ->
                        val monthName = dt.month.name.lowercase().replaceFirstChar { it.uppercase() }
                        "${dt.dayOfMonth} $monthName ${dt.year}"
                    }
                    val isFav = artistDto.userData?.isFavorite ?: syncTrackFavoriteStatus(resolvedId)
                    setLocalFavorite(resolvedId, isFav)

                    JellyfinArtistDetail(
                        id = resolvedId,
                        name = resolvedName,
                        heroImageUrl = heroUrl,
                        logoImageUrl = logoUrl,
                        bio = artistDto.overview ?: "",
                        genres = artistDto.genres ?: emptyList(),
                        originLocation = artistDto.productionLocations?.firstOrNull(),
                        birthDateText = birthDateText,
                        isFavorite = isFav,
                        topSongs = topSongs,
                        albums = albums,
                        appearsOnAlbums = appearsOnAlbums,
                        musicVideos = musicVideos,
                        artistPlaylists = artistPlaylists,
                        similarArtists = filteredSimilar
                    )
                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching artist details", e)
                null
            }
        }

    suspend fun getArtistCoreDetails(
        artistId: UUID?,
        artistName: String
    ): JellyfinArtistDetail? =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""

            try {
                val cleanLookupName = artistName.split(",", "&").firstOrNull()?.trim().orEmpty().ifEmpty { artistName.trim() }
                val localMatchedArtistId = if (LibrarySyncManager.isReady()) {
                    LibrarySyncManager.dao().getAllArtistsOnce().firstOrNull {
                        it.name.equals(artistName.trim(), ignoreCase = true) ||
                                it.name.equals(cleanLookupName, ignoreCase = true)
                    }?.id?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                } else null

                val resolvedId = localMatchedArtistId ?: artistId ?: run {
                    val candidates = currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "userId" to currentUserId.toString(),
                            "SearchTerm" to cleanLookupName,
                            "IncludeItemTypes" to BaseItemKind.MUSIC_ARTIST.serialName,
                            "Recursive" to "true",
                            "Limit" to "10"
                        )
                    ).content.items
                    candidates.firstOrNull { it.name.equals(artistName.trim(), ignoreCase = true) }?.id
                        ?: candidates.firstOrNull { it.name.equals(cleanLookupName, ignoreCase = true) }?.id
                        ?: candidates.firstOrNull()?.id
                        ?: return@withContext null
                }

                coroutineScope {
                    val artistDeferred = async {
                        currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                            pathTemplate = "/Items/$resolvedId",
                            queryParameters = mapOf("userId" to currentUserId.toString())
                        ).content
                    }

                    val albumsDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "UserId" to currentUserId.toString(),
                                "AlbumArtistIds" to resolvedId.toString(),
                                "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                                "Recursive" to "true",
                                "EnableUserData" to "true",
                                "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,PremiereDate,UserData,Tags,Overview,Genres",
                                "SortBy" to "PremiereDate,ProductionYear,SortName",
                                "SortOrder" to "Descending"
                            )
                        ).content.items
                    }

                    val topSongsDeferred = async {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "AlbumArtistIds" to resolvedId.toString(),
                                "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                                "Recursive" to "true",
                                "Fields" to "Tags,OfficialRating,ProductionYear",
                                "SortBy" to "PlayCount,SortName",
                                "SortOrder" to "Descending",
                                "Limit" to "300"
                            )
                        ).content.items
                    }

                    val artistDto = artistDeferred.await()
                    val resolvedName = (artistDto.name ?: artistName).trim()
                    val albumItems = albumsDeferred.await()
                    val songItems = topSongsDeferred.await()

                    val trackTagsByAlbumId = songItems
                        .filter { it.albumId != null && !it.tags.isNullOrEmpty() }
                        .groupBy { it.albumId!! }
                        .mapValues { (_, tracks) -> tracks.flatMap { it.tags.orEmpty() } }

                    val albums = albumItems.map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        val yearSuffix = item.productionYear?.toString() ?: ""
                        val tags = (item.tags.orEmpty() + trackTagsByAlbumId[item.id].orEmpty()).distinct()
                        val category = resolveReleaseCategory(tags)

                        JellyfinAlbum(
                            id = item.id,
                            title = item.name ?: "Unknown Album",
                            artist = yearSuffix.ifEmpty { item.albumArtist ?: resolvedName },
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isFavorite = item.userData?.isFavorite == true,
                            isEssential = resolveIsEssential(tags, item.id),
                            isExplicit = resolveIsExplicit(item),
                            overview = item.overview ?: "",
                            releaseCategory = category
                        )
                    }

                    fun topTrackRank(tags: List<String>?): Int {
                        val rankTag = tags?.firstOrNull {
                            it.startsWith("TopTracks:", ignoreCase = true)
                        } ?: return Int.MAX_VALUE
                        return rankTag.substringAfter(":").trim().toIntOrNull() ?: Int.MAX_VALUE
                    }

                    val topSongs = songItems
                        .asSequence()
                        .filter { item ->
                            item.albumArtists?.any { it.id == resolvedId || it.name.equals(resolvedName, ignoreCase = true) } == true ||
                                    item.albumArtist.equals(resolvedName, ignoreCase = true) ||
                                    item.albumArtist?.split(",", "&", ";")?.any { it.trim().equals(resolvedName, ignoreCase = true) } == true
                        }
                        .withIndex()
                        .sortedWith(compareBy({ topTrackRank(it.value.tags) }, { it.index }))
                        .map { it.value }
                        .take(25)
                        .map { item ->
                            val albumName = item.album ?: "Single"
                            val yearStr = item.productionYear?.toString()
                            val albumAndYear = if (yearStr != null) "$albumName · $yearStr" else albumName
                            val artItemId = item.albumId ?: item.id

                            JellyfinArtistSong(
                                id = item.id,
                                title = item.name ?: "Unknown Track",
                                artist = item.artists?.joinToString(", ") ?: resolvedName,
                                albumTitle = albumName,
                                albumAndYear = albumAndYear,
                                imageUrl = "${currentApi.baseUrl}/Items/$artItemId/Images/Primary?api_key=$token",
                                isLossless = false,
                                losslessLabel = null,
                                isExplicit = resolveIsExplicit(item)
                            )
                        }
                        .toList()

                    val heroUrl = when {
                        !artistDto.backdropImageTags.isNullOrEmpty() ->
                            "${currentApi.baseUrl}/Items/$resolvedId/Images/Backdrop/0?api_key=$token"
                        !artistDto.imageTags.isNullOrEmpty() ->
                            "${currentApi.baseUrl}/Items/$resolvedId/Images/Primary?api_key=$token"
                        else -> null
                    }

                    val logoTag = artistDto.imageTags?.get(ImageType.LOGO)
                    val logoUrl = if (logoTag != null) {
                        "${currentApi.baseUrl}/Items/$resolvedId/Images/Logo?tag=$logoTag&api_key=$token"
                    } else null

                    val birthDateText = artistDto.premiereDate?.let { dt ->
                        val monthName = dt.month.name.lowercase().replaceFirstChar { it.uppercase() }
                        "${dt.dayOfMonth} $monthName ${dt.year}"
                    }

                    val isFav = artistDto.userData?.isFavorite == true
                    setLocalFavorite(resolvedId, isFav)

                    val combinedGenres = (
                            resolveItemGenres(artistDto) +
                                    albumItems.flatMap { resolveItemGenres(it) }
                            ).distinctBy { it.lowercase() }

                    JellyfinArtistDetail(
                        id = resolvedId,
                        name = resolvedName,
                        heroImageUrl = heroUrl,
                        logoImageUrl = logoUrl,
                        bio = artistDto.overview ?: "",
                        genres = combinedGenres,
                        originLocation = artistDto.productionLocations?.firstOrNull(),
                        birthDateText = birthDateText,
                        isFavorite = isFav,
                        topSongs = topSongs,
                        albums = albums
                    )
                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching core artist details", e)
                null
            }
        }

    data class JellyfinArtistExtras(
        val appearsOnAlbums: List<JellyfinAlbum> = emptyList(),
        val musicVideos: List<JellyfinMusicVideo> = emptyList(),
        val artistPlaylists: List<JellyfinPlaylist> = emptyList(),
        val similarArtists: List<JellyfinArtist> = emptyList()
    )

    suspend fun getArtistExtras(
        resolvedId: UUID,
        resolvedName: String,
        primaryAlbumIds: Set<UUID>,
        genres: List<String>,
        forceNetwork: Boolean = false
    ): JellyfinArtistExtras {
        val extras = LocalSnapshotCache.getOrFetch(
            key = "artist_extras_v1_$resolvedId",
            forceNetwork = forceNetwork
        ) {
            fetchArtistExtrasFromNetwork(resolvedId, resolvedName, primaryAlbumIds, genres)
        } ?: JellyfinArtistExtras()
        return extras.copy(
            artistPlaylists = extras.artistPlaylists.map { pl ->
                pl.copy(imageUrl = localCoverUrl(pl.id) ?: pl.imageUrl)
            }
        )
    }

    private suspend fun fetchArtistExtrasFromNetwork(
        resolvedId: UUID,
        resolvedName: String,
        primaryAlbumIds: Set<UUID>,
        genres: List<String>
    ): JellyfinArtistExtras = withContext(Dispatchers.IO) {
        val currentApi = api ?: return@withContext JellyfinArtistExtras()
        val currentUserId = userId ?: return@withContext JellyfinArtistExtras()
        val token = currentApi.accessToken ?: ""

        coroutineScope {
            // 1. Appears On: Check local Room tracks first (0ms), fallback to lightweight network query
            val appearsOnDeferred = async {
                val localAppears = if (LibrarySyncManager.isReady()) {
                    val dao = LibrarySyncManager.dao()
                    val matchingTracks = dao.getTracksByArtistLocal(resolvedName)
                        .filter { track ->
                            track.artist.split(",", "&").any { it.trim().equals(resolvedName, ignoreCase = true) }
                        }
                    val primaryTitles = primaryAlbumIds.map { it.toString().lowercase() }.toSet()
                    val allAlbumsByTitle = dao.getAllAlbumsOnce()
                        .filter { it.id.lowercase() !in primaryTitles && !it.artistName.equals(resolvedName, ignoreCase = true) }
                        .associateBy { it.title.lowercase().trim() }

                    matchingTracks
                        .mapNotNull { t -> allAlbumsByTitle[t.albumTitle.lowercase().trim()] }
                        .distinctBy { it.id }
                        .take(15)
                        .mapNotNull { alb ->
                            runCatching {
                                JellyfinAlbum(
                                    id = UUID.fromString(alb.id),
                                    title = alb.title,
                                    artist = alb.artistName,
                                    imageUrl = alb.imageUrl,
                                    isExplicit = alb.isExplicit
                                )
                            }.getOrNull()
                        }
                } else emptyList()

                if (localAppears.isNotEmpty()) return@async localAppears

                runCatching {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "UserId" to currentUserId.toString(),
                            "ArtistIds" to resolvedId.toString(),
                            "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                            "Recursive" to "true",
                            "Fields" to "OfficialRating",
                            "Limit" to "35"
                        )
                    ).content.items
                        .filter { it.albumId != null && it.albumId !in primaryAlbumIds }
                        .distinctBy { it.albumId }
                        .take(15)
                        .map { track ->
                            val albId = track.albumId!!
                            JellyfinAlbum(
                                id = albId,
                                title = track.album ?: "Unknown Album",
                                artist = track.albumArtist ?: track.artists?.firstOrNull() ?: "Various Artists",
                                imageUrl = "${currentApi.baseUrl}/Items/$albId/Images/Primary?api_key=$token",
                                isExplicit = resolveIsExplicit(track)
                            )
                        }
                }.getOrDefault(emptyList())
            }

            // 2. Music Videos
            val videosDeferred = async {
                runCatching {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "UserId" to currentUserId.toString(),
                            "ArtistIds" to resolvedId.toString(),
                            "IncludeItemTypes" to BaseItemKind.MUSIC_VIDEO.serialName,
                            "Recursive" to "true",
                            "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Tags",
                            "SortBy" to "ProductionYear,SortName",
                            "SortOrder" to "Descending",
                            "Limit" to "15"
                        )
                    ).content.items.map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        JellyfinMusicVideo(
                            id = item.id,
                            title = item.name ?: "Music Video",
                            artist = item.artists?.joinToString(" & ") ?: resolvedName,
                            year = item.productionYear?.toString() ?: "",
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isExplicit = resolveIsExplicit(item)
                        )
                    }
                }.getOrDefault(emptyList())
            }

            // 3. Artist Playlists (Strictly ARTIST: <Name>)
            val playlistsDeferred = async {
                runCatching {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "UserId" to currentUserId.toString(),
                            "Tags" to "ARTIST: $resolvedName|ARTIST:$resolvedName",
                            "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                            "Recursive" to "true",
                            "Fields" to "PrimaryImageAspectRatio,OfficialRating,ChildCount,Tags",
                            "Limit" to "20"
                        )
                    ).content.items
                        .filterNot { isHomeOnlyPlaylist(it.tags) }
                        .filter { item ->
                            item.tags?.any { tag ->
                                tag.startsWith("ARTIST:", ignoreCase = true) &&
                                        tag.substringAfter(':').trim().equals(resolvedName, ignoreCase = true)
                            } == true
                        }
                        .take(10)
                        .map { item ->
                            val hasImg = !item.imageTags.isNullOrEmpty()
                            JellyfinPlaylist(
                                id = item.id,
                                title = item.name ?: "Playlist",
                                songCount = item.childCount ?: 0,
                                imageUrl = localCoverUrl(item.id)
                                    ?: if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                            )
                        }
                }.getOrDefault(emptyList())
            }

            // 4. Similar Artists: Try /Similar with a 1.8s timeout, fallback immediately to fast Genre-matched Album Artists
            val similarDeferred = async {
                val cachedArtistIds = if (LibrarySyncManager.isReady()) {
                    LibrarySyncManager.dao().getAllArtistsOnce().map { it.id.lowercase() }.toSet()
                } else emptySet()

                val directSimilar = kotlinx.coroutines.withTimeoutOrNull(600L) {
                    runCatching {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Artists/$resolvedId/Similar",
                            queryParameters = mapOf(
                                "UserId" to currentUserId.toString(),
                                "Fields" to "PrimaryImageAspectRatio",
                                "Limit" to "15"
                            )
                        ).content.items
                    }.getOrDefault(emptyList())
                }.orEmpty()
                    .filter {
                        it.id != resolvedId &&
                                (cachedArtistIds.isEmpty() || it.id.toString().lowercase() in cachedArtistIds)
                    }

                val combined = if (genres.isEmpty()) {
                    directSimilar
                } else {
                    val cleanGenres = genres
                        .map { it.substringAfter(':').substringAfter('=').trim() }
                        .filter { it.isNotEmpty() }
                        .distinctBy { it.lowercase() }
                        .take(4)

                    val genreArtists = coroutineScope {
                        cleanGenres.map { singleGenre ->
                            async {
                                runCatching {
                                    currentApi.get<BaseItemDtoQueryResult>(
                                        pathTemplate = "/Artists/AlbumArtists",
                                        queryParameters = mapOf(
                                            "UserId" to currentUserId.toString(),
                                            "Genres" to singleGenre,
                                            "Fields" to "PrimaryImageAspectRatio",
                                            "SortBy" to "Random",
                                            "Limit" to "30"
                                        )
                                    ).content.items
                                }.getOrDefault(emptyList())
                            }
                        }.flatMap { it.await() }
                    }
                    (directSimilar + genreArtists)
                }
                combined
                    .filter {
                        it.id != resolvedId &&
                                (cachedArtistIds.isEmpty() || it.id.toString().lowercase() in cachedArtistIds)
                    }
                    .distinctBy { it.name?.lowercase() ?: it.id.toString() }
                    .shuffled()
                    .take(12)
                    .map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        JellyfinArtist(
                            id = item.id,
                            name = item.name ?: "Artist",
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                        )
                    }
            }
            JellyfinArtistExtras(
                appearsOnAlbums = appearsOnDeferred.await(),
                musicVideos = videosDeferred.await(),
                artistPlaylists = playlistsDeferred.await(),
                similarArtists = similarDeferred.await()
            )
        }
    }
    suspend fun getArtistDetails(
        artistId: UUID?,
        artistName: String,
        forceNetwork: Boolean = false
    ): JellyfinArtistDetail? {
        val detail = LocalSnapshotCache.getOrFetch(
            key = "artist_detail_v4_${artistId ?: artistName.lowercase().trim()}",
            forceNetwork = forceNetwork
        ) {
            fetchArtistDetailsFromNetwork(artistId, artistName)
        } ?: return null
        return detail.copy(
            artistPlaylists = detail.artistPlaylists.map { pl ->
                pl.copy(imageUrl = localCoverUrl(pl.id) ?: pl.imageUrl)
            }
        )
    }
    suspend fun resolveArtistFavoriteState(
        artistId: UUID,
        artistName: String
    ): Pair<UUID, Boolean> = withContext(Dispatchers.IO) {
        val currentApi = api ?: return@withContext (artistId to isTrackFavorite(artistId))
        val currentUserId = userId ?: return@withContext (artistId to isTrackFavorite(artistId))

        // 1. Check local Room artist table first for the canonical MusicArtist UUID
        val cleanName = artistName.split(",", "&").firstOrNull()?.trim().orEmpty().ifEmpty { artistName.trim() }
        val localMatchedId = if (LibrarySyncManager.isReady()) {
            LibrarySyncManager.dao().getAllArtistsOnce().firstOrNull {
                it.id.equals(artistId.toString(), ignoreCase = true) ||
                        it.name.equals(artistName.trim(), ignoreCase = true) ||
                        it.name.equals(cleanName, ignoreCase = true)
            }?.id?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        } else null

        // 2. Verify/resolve canonical MusicArtist item ID & UserData.IsFavorite in a single lightweight call
        val resolvedId = localMatchedId ?: runCatching {
            val direct = currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                pathTemplate = "/Items/$artistId",
                queryParameters = mapOf(
                    "userId" to currentUserId.toString(),
                    "EnableUserData" to "true",
                    "Fields" to "UserData"
                )
            ).content
            direct.id
        }.getOrElse {
            runCatching {
                val candidates = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "userId" to currentUserId.toString(),
                        "SearchTerm" to cleanName,
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ARTIST.serialName,
                        "Recursive" to "true",
                        "EnableUserData" to "true",
                        "Fields" to "UserData",
                        "Limit" to "5"
                    )
                ).content.items
                (candidates.firstOrNull { it.name.equals(artistName.trim(), ignoreCase = true) }
                    ?: candidates.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
                    ?: candidates.firstOrNull())?.id
            }.getOrNull() ?: artistId
        }

        val isFav = syncTrackFavoriteStatus(resolvedId)
        resolvedId to isFav
    }

    suspend fun syncTrackFavoriteStatus(itemId: UUID): Boolean =
        withContext(Dispatchers.IO) {
            if (itemId in pendingFavoriteWrites) return@withContext (itemId in favoriteTrackIds)
            val lastWrite = recentFavoriteWrites[itemId]
            if (lastWrite != null && System.currentTimeMillis() - lastWrite < FAV_TRUST_MS) {
                return@withContext (itemId in favoriteTrackIds)
            }
            val currentApi = api ?: return@withContext (itemId in favoriteTrackIds)
            val currentUserId = userId ?: return@withContext (itemId in favoriteTrackIds)
            runCatching {
                val dto = currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                    pathTemplate = "/Items/$itemId",
                    queryParameters = mapOf(
                        "userId" to currentUserId.toString(),
                        "EnableUserData" to "true",
                        "Fields" to "UserData"
                    )
                ).content
                val isFav = dto.userData?.isFavorite == true
                // A write may have started while we were waiting for the server
                if (itemId in pendingFavoriteWrites) return@runCatching (itemId in favoriteTrackIds)
                setLocalFavorite(itemId, isFav)
                isFav
            }.getOrDefault(itemId in favoriteTrackIds)
        }
    fun isTrackFavorite(itemId: UUID): Boolean {
        return itemId in favoriteTrackIds
    }

    suspend fun setFavorite(itemId: UUID, isFavorite: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            pendingFavoriteWrites.add(itemId)
            try {
                // Update instantly so every screen shows the new state right away
                setLocalFavorite(itemId, isFavorite)

                val currentApi = api
                val currentUserId = userId
                val baseUrl = currentApi?.baseUrl?.trimEnd('/')
                val token = currentApi?.accessToken
                if (currentApi == null || currentUserId == null || baseUrl == null || token == null) {
                    setLocalFavorite(itemId, !isFavorite)
                    return@withContext false
                }

                fun sendFavoriteRequest(endpoint: String): Boolean = runCatching {
                    val conn = (java.net.URL(endpoint).openConnection() as java.net.HttpURLConnection).apply {
                        requestMethod = if (isFavorite) "POST" else "DELETE"
                        connectTimeout = 6_000
                        readTimeout = 8_000
                        val authHeader = buildMediaBrowserAuthHeader(token)
                        setRequestProperty("X-Emby-Token", token)
                        setRequestProperty("Authorization", authHeader)
                        setRequestProperty("Accept", "application/json")
                        if (isFavorite) {
                            doOutput = true
                            setFixedLengthStreamingMode(0)
                        }
                    }
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        val err = conn.errorStream?.bufferedReader()?.readText()
                        android.util.Log.e("JellyfinManager", "setFavorite($endpoint) HTTP $code: $err")
                    }
                    conn.disconnect()
                    code in 200..299
                }.getOrElse { e ->
                    android.util.Log.e("JellyfinManager", "setFavorite($endpoint) exception", e)
                    false
                }

                val ok = sendFavoriteRequest("$baseUrl/Users/$currentUserId/FavoriteItems/$itemId") ||
                        sendFavoriteRequest("$baseUrl/UserFavoriteItems/$itemId?userId=$currentUserId")
                // If the server rejected it, undo the instant update
                if (!ok) {
                    setLocalFavorite(itemId, !isFavorite)
                } else {
                    val nowMs = System.currentTimeMillis()
                    recentFavoriteWrites[itemId] = nowMs
                    appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
                        if (isFavorite) putLong("fav_ts_$itemId", nowMs)
                        else remove("fav_ts_$itemId")
                    }
                    if (isFavorite && AppSettingsManager.autoDownloadFavorites) {
                        appScope.launch {
                            autoDownloadFavoritedItem(itemId)
                        }
                    }
                    if (LibrarySyncManager.isReady()) {
                        runCatching {
                            val dao = LibrarySyncManager.dao()
                            val idStr = itemId.toString()
                            val updatedTracks = dao.getAllTracksOnce().map { entity ->
                                if (entity.id.equals(idStr, ignoreCase = true)) {
                                    entity.copy(isFavorite = isFavorite)
                                } else {
                                    entity
                                }
                            }
                            if (updatedTracks.isNotEmpty()) {
                                dao.upsertTracks(updatedTracks)
                            }
                            dao.updateAlbumFavorite(idStr, isFavorite)
                            dao.updateArtistFavorite(idStr, isFavorite)
                            dao.updatePlaylistFavorite(idStr, isFavorite)
                        }
                    }
                    SmartPlaylistEvaluator.recordTrackFavorite(itemId, isFavorite)
                    LocalSnapshotCache.invalidate("artist_detail_v4_$itemId")
                    LocalSnapshotCache.invalidate("album_detail_$itemId")
                    LocalSnapshotCache.invalidate("playlist_detail_v3_$itemId")
                    LibrarySyncManager.notifyPlaylistsChanged()
                }
                ok
            } finally {
                pendingFavoriteWrites.remove(itemId)
            }
        }

    suspend fun toggleTrackFavorite(itemId: UUID): Boolean {
        setFavorite(itemId, !isTrackFavorite(itemId))
        return isTrackFavorite(itemId)
    }

    val FAVOURITE_SONGS_PLAYLIST_ID: UUID =
        UUID.nameUUIDFromBytes("lunar_virtual_favourite_songs".toByteArray())

    fun getFavoriteTimestamp(itemId: UUID): Long =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getLong("fav_ts_$itemId", 0L) ?: 0L

    private suspend fun autoDownloadFavoritedItem(itemId: UUID) {
        val ctx = appContext ?: return
        val currentApi = api ?: return
        val currentUserId = userId ?: return
        DownloadManager.init(ctx)

        runCatching {
            val dto = currentApi.get<org.jellyfin.sdk.model.api.BaseItemDto>(
                pathTemplate = "/Items/$itemId",
                queryParameters = mapOf("userId" to currentUserId.toString())
            ).content

            when (dto.type) {
                BaseItemKind.AUDIO -> {
                    val artId = dto.albumId ?: dto.id
                    val track = PlayingTrack(
                        id = dto.id,
                        title = dto.name ?: "Unknown Track",
                        artist = formatArtistList(dto.artists).ifEmpty { dto.albumArtist ?: "Unknown Artist" },
                        albumTitle = dto.album ?: "Single",
                        albumId = dto.albumId,
                        discNumber = dto.parentIndexNumber ?: 1,
                        trackNumber = dto.indexNumber ?: 1,
                        imageUrl = "${currentApi.baseUrl}/Items/$artId/Images/Primary?api_key=${currentApi.accessToken}",
                        isExplicit = resolveIsExplicit(dto)
                    )
                    DownloadManager.enqueueTrack(track)
                }
                BaseItemKind.MUSIC_ALBUM -> {
                    val detail = getAlbumDetails(itemId, forceNetwork = true) ?: return@runCatching
                    val tracks = detail.tracks.map { t ->
                        PlayingTrack(
                            id = t.id,
                            title = t.title,
                            artist = t.artist,
                            albumTitle = detail.title,
                            albumId = detail.id,
                            discNumber = t.discNumber,
                            trackNumber = t.trackNumber,
                            imageUrl = detail.imageUrl,
                            isLossless = t.isLossless,
                            losslessLabel = t.losslessLabel,
                            isExplicit = t.isExplicit
                        )
                    }
                    if (tracks.isNotEmpty()) DownloadManager.enqueueTracks(tracks)
                }
                BaseItemKind.PLAYLIST -> {
                    val detail = getPlaylistDetails(itemId, forceNetwork = true) ?: return@runCatching
                    if (detail.tracks.isNotEmpty()) DownloadManager.enqueueTracks(detail.tracks)
                }
                else -> Unit
            }
        }
    }

    suspend fun getFavoriteSongsSorted(forceNetwork: Boolean = true): List<PlayingTrack> = withContext(Dispatchers.IO) {
        if (!forceNetwork && LibrarySyncManager.isReady()) {
            val localFavs = LibrarySyncManager.dao().getAllTracksOnce()
                .mapNotNull { entity ->
                    val uid = runCatching { UUID.fromString(entity.id) }.getOrNull() ?: return@mapNotNull null
                    if (!entity.isFavorite && !isTrackFavorite(uid)) return@mapNotNull null
                    PlayingTrack(
                        id = uid,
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
                }
                .sortedByDescending { getFavoriteTimestamp(it.id) }
            if (localFavs.isNotEmpty()) return@withContext localFavs
        }

        val currentApi = api
        val currentUserId = userId
        val token = currentApi?.accessToken ?: ""
        val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val remoteItems = if (currentApi != null && currentUserId != null) {
            runCatching {
                currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                        "Recursive" to "true",
                        "Filters" to "IsFavorite",
                        "EnableUserData" to "true",
                        "Fields" to "MediaSources,OfficialRating,PrimaryImageAspectRatio,DateCreated,UserData",
                        "Limit" to "2000"
                    )
                ).content.items
            }.getOrDefault(emptyList())
        } else emptyList()

        val sortedDtos = remoteItems.sortedByDescending { item ->
            setLocalFavorite(item.id, true)
            val localTs = prefs?.getLong("fav_ts_${item.id}", 0L) ?: 0L
            if (localTs > 0L) {
                localTs
            } else {
                val fallbackTs = item.userData?.lastPlayedDate
                    ?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
                    ?: item.dateCreated?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
                    ?: 1L
                prefs?.edit { putLong("fav_ts_${item.id}", fallbackTs) }
                fallbackTs
            }
        }

        val remoteIds = sortedDtos.map { it.id }.toSet()
        val extraLocalFavTracks = if (LibrarySyncManager.isReady()) {
            LibrarySyncManager.dao().getAllTracksOnce().mapNotNull { entity ->
                val uid = runCatching { UUID.fromString(entity.id) }.getOrNull() ?: return@mapNotNull null
                if (uid in remoteIds || !isTrackFavorite(uid)) return@mapNotNull null
                PlayingTrack(
                    id = uid,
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
            }
        } else emptyList()

        if ((sortedDtos.isNotEmpty() || extraLocalFavTracks.isNotEmpty()) && currentApi != null) {
            val remoteTracks = sortedDtos.map { item ->
                val source = item.mediaSources?.firstOrNull()
                val audioStream = source?.mediaStreams?.firstOrNull {
                    it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                }
                val (lossless, qualityLabel) = formatAudioQuality(
                    container = source?.container,
                    codec = audioStream?.codec,
                    profile = audioStream?.profile,
                    channelLayout = audioStream?.channelLayout,
                    channels = audioStream?.channels,
                    bitDepth = audioStream?.bitDepth,
                    sampleRate = audioStream?.sampleRate,
                    bitRate = audioStream?.bitRate
                )
                val artId = item.albumId ?: item.id
                PlayingTrack(
                    id = item.id,
                    title = item.name ?: "Unknown Track",
                    artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                    albumTitle = item.album ?: "Single",
                    albumId = item.albumId,
                    discNumber = item.parentIndexNumber ?: 1,
                    trackNumber = item.indexNumber ?: 1,
                    imageUrl = "${currentApi.baseUrl}/Items/$artId/Images/Primary?api_key=$token",
                    isLossless = lossless,
                    losslessLabel = qualityLabel,
                    isExplicit = resolveIsExplicit(item)
                )
            }
            return@withContext (remoteTracks + extraLocalFavTracks)
                .distinctBy { it.id }
                .sortedByDescending { getFavoriteTimestamp(it.id) }
        }

        // Offline fallback from local Room DB + in-memory favoriteTrackIds
        if (LibrarySyncManager.isReady()) {
            LibrarySyncManager.dao().getAllTracksOnce()
                .mapNotNull { entity ->
                    val uid = runCatching { UUID.fromString(entity.id) }.getOrNull() ?: return@mapNotNull null
                    if (!isTrackFavorite(uid)) return@mapNotNull null
                    PlayingTrack(
                        id = uid,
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
                }
                .sortedByDescending { getFavoriteTimestamp(it.id) }
        } else emptyList()
    }

    suspend fun getFavouriteSongsPlaylistDetail(forceNetwork: Boolean = true): JellyfinPlaylistDetail {
        val tracks = getFavoriteSongsSorted(forceNetwork = forceNetwork)
        val summary = "${tracks.size} ${if (tracks.size == 1) "song" else "songs"}"
        return JellyfinPlaylistDetail(
            id = FAVOURITE_SONGS_PLAYLIST_ID,
            title = "Favourite Songs",
            imageUrl = tracks.firstOrNull()?.imageUrl,
            summaryText = summary,
            lastUpdatedText = "Auto-updated",
            overview = "",
            isFavorite = true,
            tracks = tracks
        )
    }

    suspend fun getFavoriteAlbums(forceNetwork: Boolean = false): List<JellyfinAlbum> = withContext(Dispatchers.IO) {
        if (!forceNetwork && LibrarySyncManager.isReady()) {
            val localAlbums = LibrarySyncManager.dao().getAllAlbumsOnce()
                .filter { entity ->
                    val uid = runCatching { UUID.fromString(entity.id) }.getOrNull()
                    entity.isFavorite || (uid != null && isTrackFavorite(uid))
                }
                .mapNotNull { entity ->
                    runCatching {
                        JellyfinAlbum(
                            id = UUID.fromString(entity.id),
                            title = entity.title,
                            artist = entity.artistName,
                            imageUrl = entity.imageUrl,
                            isFavorite = true,
                            isExplicit = entity.isExplicit
                        )
                    }.getOrNull()
                }
                .sortedByDescending { getFavoriteTimestamp(it.id) }
            if (localAlbums.isNotEmpty()) return@withContext localAlbums
        }

        val currentApi = api
        val currentUserId = userId
        val token = currentApi?.accessToken ?: ""

        if (currentApi != null && currentUserId != null) {
            val remote = runCatching {
                currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                        "Recursive" to "true",
                        "Filters" to "IsFavorite",
                        "EnableUserData" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,Tags,UserData,DateCreated",
                        "Limit" to "500"
                    )
                ).content.items
            }.getOrNull()

            if (remote != null) {
                return@withContext remote
                    .sortedByDescending { item ->
                        val localTs = getFavoriteTimestamp(item.id)
                        if (localTs > 0L) localTs
                        else item.dateCreated?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                    }
                    .map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        JellyfinAlbum(
                            id = item.id,
                            title = item.name ?: "Unknown Album",
                            artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isFavorite = true,
                            isEssential = resolveIsEssential(item.tags, item.id),
                            isExplicit = resolveIsExplicit(item)
                        )
                    }
            }
        }

        if (LibrarySyncManager.isReady()) {
            LibrarySyncManager.dao().getAllAlbumsOnce()
                .filter { entity ->
                    val uid = runCatching { UUID.fromString(entity.id) }.getOrNull()
                    entity.isFavorite || (uid != null && isTrackFavorite(uid))
                }
                .mapNotNull { entity ->
                    runCatching {
                        JellyfinAlbum(
                            id = UUID.fromString(entity.id),
                            title = entity.title,
                            artist = entity.artistName,
                            imageUrl = entity.imageUrl,
                            isFavorite = true,
                            isExplicit = entity.isExplicit
                        )
                    }.getOrNull()
                }
        } else emptyList()
    }

    suspend fun getFavoritePlaylists(forceNetwork: Boolean = false): List<JellyfinPlaylist> = withContext(Dispatchers.IO) {
        if (!forceNetwork && LibrarySyncManager.isReady()) {
            val localPls = LibrarySyncManager.dao().getAllPlaylistsOnce()
                .mapNotNull { entity ->
                    val uid = runCatching { UUID.fromString(entity.id) }.getOrNull() ?: return@mapNotNull null
                    if (!isTrackFavorite(uid)) return@mapNotNull null
                    JellyfinPlaylist(
                        id = uid,
                        title = entity.title,
                        songCount = entity.songCount,
                        imageUrl = localCoverUrl(uid) ?: entity.imageUrl
                    )
                }
                .sortedByDescending { getFavoriteTimestamp(it.id) }
            if (localPls.isNotEmpty()) return@withContext localPls
        }

        val currentApi = api
        val currentUserId = userId
        val token = currentApi?.accessToken ?: ""

        if (currentApi != null && currentUserId != null) {
            val remote = runCatching {
                currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Filters" to "IsFavorite",
                        "EnableUserData" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,ChildCount,Tags,UserData,DateCreated",
                        "Limit" to "200"
                    )
                ).content.items
            }.getOrNull()

            if (remote != null) {
                return@withContext remote
                    .filterNot { isHomeOnlyPlaylist(it.tags) }
                    .sortedByDescending { item ->
                        val localTs = getFavoriteTimestamp(item.id)
                        if (localTs > 0L) localTs
                        else item.dateCreated?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                    }
                    .map { item ->
                        val primaryTag = item.imageTags?.get(ImageType.PRIMARY)
                        val coverUrl = when {
                            primaryTag != null -> "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?tag=$primaryTag&api_key=$token"
                            !item.imageTags.isNullOrEmpty() -> "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                            else -> null
                        }
                        JellyfinPlaylist(
                            id = item.id,
                            title = item.name ?: "Untitled Playlist",
                            songCount = item.childCount ?: 0,
                            imageUrl = localCoverUrl(item.id) ?: coverUrl
                        )
                    }
            }
        }
        emptyList()
    }

    suspend fun getFavoriteArtists(forceNetwork: Boolean = false): List<JellyfinArtist> = withContext(Dispatchers.IO) {
        if (!forceNetwork && LibrarySyncManager.isReady()) {
            val localArtists = LibrarySyncManager.dao().getAllArtistsOnce()
                .mapNotNull { entity ->
                    val uid = runCatching { UUID.fromString(entity.id) }.getOrNull() ?: return@mapNotNull null
                    if (!isTrackFavorite(uid)) return@mapNotNull null
                    JellyfinArtist(
                        id = uid,
                        name = entity.name,
                        imageUrl = entity.imageUrl
                    )
                }
            if (localArtists.isNotEmpty()) return@withContext localArtists
        }

        val currentApi = api ?: return@withContext emptyList()
        val currentUserId = userId ?: return@withContext emptyList()
        val token = currentApi.accessToken ?: ""

        runCatching {
            currentApi.get<BaseItemDtoQueryResult>(
                pathTemplate = "/Users/$currentUserId/Items",
                queryParameters = mapOf(
                    "IncludeItemTypes" to BaseItemKind.MUSIC_ARTIST.serialName,
                    "Recursive" to "true",
                    "Filters" to "IsFavorite",
                    "Fields" to "PrimaryImageAspectRatio,SortName",
                    "SortBy" to ItemSortBy.SORT_NAME.serialName,
                    "SortOrder" to SortOrder.ASCENDING.serialName,
                    "Limit" to "500"
                )
            ).content.items.map { item ->
                val hasImg = !item.imageTags.isNullOrEmpty()
                JellyfinArtist(
                    id = item.id,
                    name = item.name ?: "Unknown Artist",
                    imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun toggleAlbumEssential(albumId: UUID, makeEssential: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext false
            val currentUserId = userId ?: return@withContext false
            val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext false
            val token = currentApi.accessToken ?: return@withContext false
            val authHeader = buildMediaBrowserAuthHeader(token)

            // Save local override immediately so UI & caches reflect the toggle even on non-admin accounts
            appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit {
                putString("album_essential_override_$albumId", makeEssential.toString())
            }

            essentialVersion++

            var artistIdToInvalidate: UUID? = null
            var artistNameToInvalidate: String? = null
            var genresToInvalidate: List<String> = emptyList()

            val serverOk = runCatching {
                val getConn = (java.net.URL("$baseUrl/Items/$albumId?userId=$currentUserId").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Accept", "application/json")
                }
                val itemJson = if (getConn.responseCode in 200..299) {
                    org.json.JSONObject(getConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                } else null
                getConn.disconnect()

                if (itemJson == null) return@runCatching false

                artistNameToInvalidate = itemJson.optString("AlbumArtist").takeIf { it.isNotBlank() }
                val albumArtistsArr = itemJson.optJSONArray("AlbumArtists")
                if (albumArtistsArr != null && albumArtistsArr.length() > 0) {
                    val firstArtist = albumArtistsArr.optJSONObject(0)
                    val rawArtistId = firstArtist?.optString("Id").orEmpty()
                    artistIdToInvalidate = runCatching { UUID.fromString(rawArtistId) }.getOrNull()
                    if (artistNameToInvalidate == null) {
                        artistNameToInvalidate = firstArtist?.optString("Name")?.takeIf { it.isNotBlank() }
                    }
                }

                val existingTagsArr = itemJson.optJSONArray("Tags") ?: org.json.JSONArray()
                val keptTags = mutableListOf<String>()
                for (i in 0 until existingTagsArr.length()) {
                    val t = existingTagsArr.optString(i)
                    val isEssentialTag = t.equals("Essential", ignoreCase = true) ||
                            t.equals("Essentials", ignoreCase = true) ||
                            t.startsWith("ESSENTIAL:", ignoreCase = true) ||
                            t.startsWith("ESSENTIAL=", ignoreCase = true)
                    if (t.isNotBlank() && !isEssentialTag) {
                        keptTags.add(t)
                    }
                }
                if (makeEssential) {
                    keptTags.add("Essential")
                }
                genresToInvalidate = extractTagGenres(keptTags)

                itemJson.put("Tags", org.json.JSONArray(keptTags))

                val updateBytes = itemJson.toString().toByteArray(Charsets.UTF_8)
                val updateConn = (java.net.URL("$baseUrl/Items/$albumId").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Content-Type", "application/json")
                    setFixedLengthStreamingMode(updateBytes.size)
                    doOutput = true
                }
                updateConn.outputStream.use { it.write(updateBytes) }
                val code = updateConn.responseCode
                if (code !in 200..299) {
                    val err = updateConn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    android.util.Log.w("JellyfinManager", "toggleAlbumEssential HTTP $code: $err")
                }
                updateConn.disconnect()
                code in 200..299
            }.getOrDefault(false)

            // Keep local override in SharedPreferences so in-memory screens stay synced with essentialVersion

            // Invalidate cached snapshots so AlbumDetail, ArtistDetail, and GenreDetail pick up the change
            LocalSnapshotCache.invalidate("album_detail_$albumId")
            artistIdToInvalidate?.let { LocalSnapshotCache.invalidate("artist_detail_v4_$it") }
            artistNameToInvalidate?.let { LocalSnapshotCache.invalidate("artist_detail_v4_${it.lowercase().trim()}") }
            genresToInvalidate.forEach { g ->
                LocalSnapshotCache.invalidate("genre_detail_v8_${g.lowercase().trim()}")
            }
            SmartPlaylistEvaluator.clearCache()
            true
        }

    suspend fun getNewTabContent(
        forceNetwork: Boolean = false
    ): JellyfinNewTabContent {
        val raw = LocalSnapshotCache.getOrFetch(
            key = "new_tab_content_release_date_v3",
            forceNetwork = forceNetwork
        ) {
            fetchNewTabContentFromNetwork()
        } ?: JellyfinNewTabContent(emptyList(), emptyList(), emptyList())

        return raw.copy(
            updatedPlaylists = raw.updatedPlaylists.map { item ->
                val local = localCoverUrl(item.id)
                if (local != null) item.copy(bannerUrl = local, squareCoverUrl = local) else item
            }
        )
    }

    private suspend fun fetchNewTabContentFromNetwork(): JellyfinNewTabContent =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext JellyfinNewTabContent(emptyList(), emptyList(), emptyList())
            val currentUserId = userId ?: return@withContext JellyfinNewTabContent(emptyList(), emptyList(), emptyList())
            val token = currentApi.accessToken ?: ""

            try {
                // 1. Top Banner Carousel: ONLY Albums sorted by Release Date (PremiereDate, then ProductionYear)
                val releaseDateAlbumsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,BackdropImageTags,OfficialRating,Overview,Genres,Tags,ProductionYear,PremiereDate",
                        "SortBy" to "PremiereDate,ProductionYear,DateCreated",
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to "10"
                    )
                ).content

                val combinedBanners = releaseDateAlbumsRes.items.map { item ->
                    val primaryUrl = if (!item.imageTags.isNullOrEmpty()) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                    } else null
                    val bannerUrl = if (!item.backdropImageTags.isNullOrEmpty()) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Backdrop/0?api_key=$token"
                    } else primaryUrl

                    val rawSub = item.albumArtist ?: item.artists?.firstOrNull() ?: item.genres?.firstOrNull() ?: ""
                    val cleanSubtitle = rawSub.replace(blockedCuratorPrefix, "", ignoreCase = true).trim()

                    JellyfinNewBannerItem(
                        id = item.id,
                        eyebrow = item.productionYear?.toString()?.let { "RELEASED $it" } ?: "NEW RELEASE",
                        title = item.name ?: "New Album",
                        subtitle = cleanSubtitle,
                        caption = item.overview ?: "",
                        bannerUrl = bannerUrl,
                        squareCoverUrl = primaryUrl,
                        isPlaylist = false
                    )
                }

                // Fetch Updated Playlists & Recently Added Albums for the sections below
                val playlistsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,BackdropImageTags,OfficialRating,Overview,Genres,Tags,ChildCount",
                        "SortBy" to ItemSortBy.DATE_CREATED.serialName,
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to "25"
                    )
                ).content

                val recentAlbumsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,BackdropImageTags,OfficialRating,Overview,Genres,Tags,ProductionYear",
                        "SortBy" to ItemSortBy.DATE_CREATED.serialName,
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to "14"
                    )
                ).content

                val playlistBanners = playlistsRes.items
                    .filterNot { isHomeOnlyPlaylist(it.tags) }
                    .take(15)
                    .map { item ->
                        val primaryUrl = if (!item.imageTags.isNullOrEmpty()) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                        } else null
                        val bannerUrl = if (!item.backdropImageTags.isNullOrEmpty()) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Backdrop/0?api_key=$token"
                        } else primaryUrl

                        val rawGenre = item.genres?.firstOrNull() ?: "Playlist"
                        val cleanSubtitle = rawGenre.replace(blockedCuratorPrefix, "", ignoreCase = true).trim()
                            .ifEmpty { "Playlist" }

                        JellyfinNewBannerItem(
                            id = item.id,
                            eyebrow = "JUST UPDATED",
                            title = item.name ?: "Playlist",
                            subtitle = cleanSubtitle,
                            caption = item.overview ?: "",
                            bannerUrl = bannerUrl,
                            squareCoverUrl = primaryUrl,
                            isPlaylist = true,
                            songCount = item.childCount ?: 0
                        )
                    }

                // 2. Best New Songs (Newest tracks tagged "Popular", shuffled randomly)
                val songsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                        "Recursive" to "true",
                        "Tags" to "Popular",
                        "Fields" to "MediaSources,OfficialRating,Tags,PrimaryImageAspectRatio,ProductionYear,PremiereDate",
                        "SortBy" to "PremiereDate,ProductionYear,DateCreated",
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to "40"
                    )
                ).content

                val bestNewSongs = songsRes.items
                    .filter { item ->
                        item.tags?.any { it.equals("Popular", ignoreCase = true) } == true
                    }
                    .take(24)
                    .shuffled()
                    .take(16)
                    .map { item ->
                        val source = item.mediaSources?.firstOrNull()
                        val audioStream = source?.mediaStreams?.firstOrNull {
                            it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                        }
                        val (lossless, qualityLabel) = formatAudioQuality(
                            container = source?.container,
                            codec = audioStream?.codec,
                            profile = audioStream?.profile,
                            channelLayout = audioStream?.channelLayout,
                            channels = audioStream?.channels,
                            bitDepth = audioStream?.bitDepth,
                            sampleRate = audioStream?.sampleRate,
                            bitRate = audioStream?.bitRate
                        )
                        val trackExplicit = resolveIsExplicit(item)
                        val artId = item.albumId ?: item.id
                        val artUrl = "${currentApi.baseUrl}/Items/$artId/Images/Primary?api_key=$token"

                        PlayingTrack(
                            id = item.id,
                            title = item.name ?: "Unknown Track",
                            artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                            albumTitle = item.album ?: "Single",
                            imageUrl = artUrl,
                            isLossless = lossless,
                            losslessLabel = qualityLabel,
                            isExplicit = trackExplicit
                        )
                    }

                // 3. New This Week (Recently added albums)
                val newThisWeek = recentAlbumsRes.items.map { item ->
                    val hasImg = !item.imageTags.isNullOrEmpty()
                    val explicit = resolveIsExplicit(item)
                    JellyfinAlbum(
                        id = item.id,
                        title = item.name ?: "Unknown Album",
                        artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                        imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                        isExplicit = explicit
                    )
                }

                // 4. New Music Videos (Recently added music videos)
                val videosRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_VIDEO.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Tags",
                        "SortBy" to ItemSortBy.DATE_CREATED.serialName,
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to "15"
                    )
                ).content

                val newMusicVideos = videosRes.items.map { item ->
                    val hasImg = !item.imageTags.isNullOrEmpty()
                    val explicit = resolveIsExplicit(item)
                    val rawArtist = item.artists?.joinToString(", ") ?: item.albumArtist ?: ""
                    JellyfinMusicVideo(
                        id = item.id,
                        title = item.name ?: "Music Video",
                        artist = rawArtist.replace(blockedCuratorPrefix, "", ignoreCase = true).trim(),
                        year = item.productionYear?.toString() ?: "",
                        imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                        isExplicit = explicit
                    )
                }

                JellyfinNewTabContent(
                    banners = combinedBanners,
                    bestNewSongs = bestNewSongs,
                    newThisWeek = newThisWeek,
                    updatedPlaylists = playlistBanners,
                    newMusicVideos = newMusicVideos
                )

            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching New tab content", e)
                JellyfinNewTabContent(emptyList(), emptyList(), emptyList())
            }
        }
    private fun applyLocalCoversToBannerItems(items: List<JellyfinNewBannerItem>): List<JellyfinNewBannerItem> =
        items.map { item ->
            if (!item.isPlaylist) item
            else {
                val local = localCoverUrl(item.id)
                if (local != null) item.copy(bannerUrl = local, squareCoverUrl = local) else item
            }
        }

    private fun applyLocalCoversToGenreDetail(detail: JellyfinGenreDetail): JellyfinGenreDetail =
        detail.copy(
            featuredBanners = applyLocalCoversToBannerItems(detail.featuredBanners),
            playlists = applyLocalCoversToBannerItems(detail.playlists),
            artistPlaylists = applyLocalCoversToBannerItems(detail.artistPlaylists),
            hitsByDecade = applyLocalCoversToBannerItems(detail.hitsByDecade),
            hitsByYear = applyLocalCoversToBannerItems(detail.hitsByYear)
        )

    suspend fun getGenreDetails(
        genreName: String,
        forceNetwork: Boolean = false
    ): JellyfinGenreDetail {
        val cacheKey = "genre_detail_v8_${genreName.lowercase().trim()}"
        if (!forceNetwork) {
            val cached = LocalSnapshotCache.getOrFetch<JellyfinGenreDetail>(
                key = cacheKey,
                forceNetwork = false
            ) { null }
            if (cached != null && (cached.newReleases.isNotEmpty() || cached.playlists.isNotEmpty())) {
                return applyLocalCoversToGenreDetail(cached)
            }

            if (LibrarySyncManager.isReady()) {
                val dao = LibrarySyncManager.dao()
                val allAlbums = dao.getAllAlbumsOnce()
                val allPlaylists = dao.getAllPlaylistsOnce()
                val allArtists = dao.getAllArtistsOnce()

                if (allAlbums.isNotEmpty() || allPlaylists.isNotEmpty()) {
                    val matchingPlaylists = allPlaylists.filter { pl ->
                        val tags = pl.tagsText.split("||").filter { it.isNotBlank() }
                        !isHomeOnlyPlaylist(tags) && extractTagGenres(tags).any { it.equals(genreName, ignoreCase = true) }
                    }.mapNotNull { pl ->
                        runCatching {
                            val pid = UUID.fromString(pl.id)
                            val cover = localCoverUrl(pid) ?: pl.imageUrl
                            JellyfinNewBannerItem(
                                id = pid,
                                eyebrow = "UPDATED PLAYLIST",
                                title = pl.title,
                                subtitle = genreName,
                                caption = pl.overview,
                                bannerUrl = cover,
                                squareCoverUrl = cover,
                                isPlaylist = true,
                                songCount = pl.songCount
                            )
                        }.getOrNull()
                    }

                    val decadeRegex = Regex("""(\b\d{4}s\b|\b'?\d0s\b)""", RegexOption.IGNORE_CASE)
                    val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")
                    val hitsByDecade = matchingPlaylists.filter { decadeRegex.containsMatchIn(it.title) }
                    val hitsByYear = matchingPlaylists.filter { !decadeRegex.containsMatchIn(it.title) && yearRegex.containsMatchIn(it.title) }
                    val artistPlaylists = matchingPlaylists.filter {
                        it.title.contains("Essentials", true) || it.title.contains("Next Steps", true) || it.title.contains("Deep Cuts", true)
                    }.filterNot { it in hitsByDecade || it in hitsByYear }
                    val regularPlaylists = matchingPlaylists.filterNot {
                        it in hitsByDecade || it in hitsByYear || it in artistPlaylists
                    }.ifEmpty { matchingPlaylists }

                    val matchingAlbums = allAlbums.filter { alb ->
                        alb.genresText.split("||").any { it.trim().equals(genreName, ignoreCase = true) }
                    }

                    fun toAlbum(e: AlbumEntity): JellyfinAlbum? = runCatching {
                        val uid = UUID.fromString(e.id)
                        JellyfinAlbum(
                            id = uid,
                            title = e.title,
                            artist = e.artistName,
                            imageUrl = e.imageUrl,
                            isFavorite = e.isFavorite,
                            isEssential = isAlbumEssentialOverride(uid, e.isEssential),
                            isExplicit = e.isExplicit,
                            overview = e.description,
                            releaseCategory = runCatching { ReleaseCategory.valueOf(e.releaseCategory) }.getOrDefault(ReleaseCategory.ALBUM)
                        )
                    }.getOrNull()

                    val featuredBanners = matchingAlbums
                        .filter { it.releaseCategory == ReleaseCategory.ALBUM.name }
                        .sortedWith(compareByDescending<AlbumEntity> { it.premiereDateEpoch }.thenByDescending { it.productionYear })
                        .take(8)
                        .mapNotNull { e ->
                            runCatching {
                                JellyfinNewBannerItem(
                                    id = UUID.fromString(e.id),
                                    eyebrow = if (e.productionYear > 0) "RELEASED ${e.productionYear}" else "ALBUM",
                                    title = e.title,
                                    subtitle = e.artistName,
                                    caption = e.description,
                                    bannerUrl = e.imageUrl,
                                    squareCoverUrl = e.imageUrl,
                                    isPlaylist = false
                                )
                            }.getOrNull()
                        }

                    val newReleases = matchingAlbums.sortedBy { it.title.lowercase() }.mapNotNull(::toAlbum)
                    val essentialAlbums = matchingAlbums.filter { e ->
                        val uid = runCatching { UUID.fromString(e.id) }.getOrNull()
                        val tags = e.tagsText.split("||")
                        val hasGenreEssential = tags.any {
                            it.equals("ESSENTIAL:$genreName", true) || it.equals("ESSENTIAL=$genreName", true)
                        }
                        hasGenreEssential || (uid != null && isAlbumEssentialOverride(uid, e.isEssential)) || e.isEssential
                    }.mapNotNull(::toAlbum)

                    val artistNamesInGenre = matchingAlbums.map { it.artistName.lowercase().trim() }.toSet()
                    val genreArtists = allArtists
                        .filter { it.name.lowercase().trim() in artistNamesInGenre }
                        .take(16)
                        .mapNotNull { a ->
                            runCatching {
                                JellyfinArtist(id = UUID.fromString(a.id), name = a.name, imageUrl = a.imageUrl)
                            }.getOrNull()
                        }

                    if (newReleases.isNotEmpty() || regularPlaylists.isNotEmpty()) {
                        return applyLocalCoversToGenreDetail(
                            JellyfinGenreDetail(
                                genreName = genreName,
                                featuredBanners = featuredBanners,
                                playlists = regularPlaylists,
                                newReleases = newReleases,
                                essentialAlbums = essentialAlbums,
                                artists = genreArtists,
                                artistPlaylists = artistPlaylists,
                                musicVideos = emptyList(),
                                hitsByDecade = hitsByDecade,
                                hitsByYear = hitsByYear
                            )
                        )
                    }
                }
            }
        }
        val fetched = LocalSnapshotCache.getOrFetch(
            key = cacheKey,
            forceNetwork = forceNetwork
        ) {
            fetchGenreDetailsFromNetwork(genreName)
        } ?: JellyfinGenreDetail(
            genreName = genreName,
            featuredBanners = emptyList(),
            playlists = emptyList(),
            newReleases = emptyList(),
            essentialAlbums = emptyList(),
            artists = emptyList(),
            artistPlaylists = emptyList(),
            musicVideos = emptyList(),
            hitsByDecade = emptyList(),
            hitsByYear = emptyList()
        )
        return applyLocalCoversToGenreDetail(fetched)
    }

    private suspend fun fetchGenreDetailsFromNetwork(
        genreName: String
    ): JellyfinGenreDetail =
        withContext(Dispatchers.IO) {
            val empty = JellyfinGenreDetail(
                genreName = genreName,
                featuredBanners = emptyList(),
                playlists = emptyList(),
                newReleases = emptyList(),
                essentialAlbums = emptyList(),
                artists = emptyList(),
                artistPlaylists = emptyList(),
                musicVideos = emptyList(),
                hitsByDecade = emptyList(),
                hitsByYear = emptyList()
            )
            val currentApi = api ?: return@withContext empty
            val currentUserId = userId ?: return@withContext empty
            val token = currentApi.accessToken ?: ""

            try {
                fun cleanGenreText(raw: String?): String =
                    (raw ?: "").replace(blockedCuratorPrefix, "", ignoreCase = true).trim()

                fun matchesGenreTag(item: org.jellyfin.sdk.model.api.BaseItemDto): Boolean =
                    resolveItemGenres(item).any { it.equals(genreName, ignoreCase = true) }

                // 1. Fetch Playlists matching GENRE:<genreName> tag (or SearchTerm fallback)
                val allPlaylistsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,BackdropImageTags,Overview,Genres,Tags,ChildCount",
                        "SortBy" to ItemSortBy.DATE_CREATED.serialName,
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to "200"
                    )
                ).content

                val visiblePlaylists = allPlaylistsRes.items.filterNot { isHomeOnlyPlaylist(it.tags) }
                val tagMatchedPlaylists = visiblePlaylists.filter { item ->
                    extractTagGenres(item.tags).any { it.equals(genreName, ignoreCase = true) }
                }

                val allGenrePlaylists = tagMatchedPlaylists
                    .distinctBy { it.id }
                    .map { item ->
                        val primaryUrl = if (!item.imageTags.isNullOrEmpty()) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                        } else null
                        val bannerUrl = if (!item.backdropImageTags.isNullOrEmpty()) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Backdrop/0?api_key=$token"
                        } else primaryUrl
                        val sub = cleanGenreText(extractTagGenres(item.tags).firstOrNull()).ifEmpty { genreName }

                        JellyfinNewBannerItem(
                            id = item.id,
                            eyebrow = "UPDATED PLAYLIST",
                            title = item.name ?: "Playlist",
                            subtitle = sub,
                            caption = item.overview ?: "",
                            bannerUrl = bannerUrl,
                            squareCoverUrl = primaryUrl,
                            isPlaylist = true,
                            songCount = item.childCount ?: 0
                        )
                    }

                // Partition playlists into regular, artist essentials, decade, and year playlists
                val decadeRegex = Regex("""(\b\d{4}s\b|\b'?\d0s\b)""", RegexOption.IGNORE_CASE)
                val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")

                val hitsByDecade = allGenrePlaylists.filter { decadeRegex.containsMatchIn(it.title) }
                val hitsByYear = allGenrePlaylists.filter {
                    !decadeRegex.containsMatchIn(it.title) && yearRegex.containsMatchIn(it.title)
                }
                val artistPlaylists = allGenrePlaylists.filter {
                    it.title.contains("Essentials", ignoreCase = true) ||
                            it.title.contains("Next Steps", ignoreCase = true) ||
                            it.title.contains("Deep Cuts", ignoreCase = true)
                }.filterNot { it in hitsByDecade || it in hitsByYear }

                val regularPlaylists = allGenrePlaylists.filterNot {
                    it in hitsByDecade || it in hitsByYear || it in artistPlaylists
                }.ifEmpty { allGenrePlaylists }

                // 2. Fetch all Albums in the library and match by album genre OR track genre tag
                val albumsRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                        "Recursive" to "true",
                        "EnableUserData" to "true",
                        "Fields" to "PrimaryImageAspectRatio,BackdropImageTags,Overview,ProductionYear,PremiereDate,OfficialRating,Genres,Tags,UserData,AlbumArtists,SortName",
                        "SortBy" to "PremiereDate,ProductionYear,SortName",
                        "SortOrder" to "Descending"
                    )
                ).content

                val matchingAlbumItems = albumsRes.items.filter { matchesGenreTag(it) }

                fun mapDtoToAlbum(item: org.jellyfin.sdk.model.api.BaseItemDto): JellyfinAlbum {
                    val hasImg = !item.imageTags.isNullOrEmpty()
                    val explicit = resolveIsExplicit(item)
                    return JellyfinAlbum(
                        id = item.id,
                        title = item.name ?: "Unknown Album",
                        artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                        imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                        isFavorite = item.userData?.isFavorite == true,
                        isExplicit = explicit,
                        overview = item.overview ?: "",
                        releaseCategory = resolveReleaseCategory(item.tags)
                    )
                }

                val fullAlbumsSortedByRelease = matchingAlbumItems
                    .filter { resolveReleaseCategory(it.tags) == ReleaseCategory.ALBUM }
                    .sortedWith(
                        compareByDescending<org.jellyfin.sdk.model.api.BaseItemDto> {
                            it.premiereDate?.atZone(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli() ?: 0L
                        }.thenByDescending { it.productionYear ?: 0 }
                    )

                val featuredAlbumBanners = fullAlbumsSortedByRelease.take(8).map { item ->
                    val primaryUrl = if (!item.imageTags.isNullOrEmpty()) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                    } else null
                    val bannerUrl = if (!item.backdropImageTags.isNullOrEmpty()) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Backdrop/0?api_key=$token"
                    } else primaryUrl
                    val artistSub = cleanGenreText(
                        item.albumArtist ?: item.artists?.firstOrNull()
                    ).ifEmpty { genreName }

                    JellyfinNewBannerItem(
                        id = item.id,
                        eyebrow = item.productionYear?.toString()?.let { "RELEASED $it" } ?: "ALBUM",
                        title = item.name ?: "Unknown Album",
                        subtitle = artistSub,
                        caption = item.overview ?: "",
                        bannerUrl = bannerUrl,
                        squareCoverUrl = primaryUrl,
                        isPlaylist = false
                    )
                }

                val newReleases = matchingAlbumItems
                    .sortedBy { (it.sortName ?: it.name ?: "").lowercase() }
                    .map { mapDtoToAlbum(it) }

                val dedicatedEssentialItems = listOf(
                    "Essential",
                    "Essentials",
                    "ESSENTIAL:$genreName",
                    "ESSENTIAL=$genreName"
                ).flatMap { tagQuery ->
                    runCatching {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                                "Recursive" to "true",
                                "EnableUserData" to "true",
                                "Tags" to tagQuery,
                                "Fields" to "PrimaryImageAspectRatio,ProductionYear,PremiereDate,OfficialRating,Genres,Tags,UserData",
                                "SortBy" to "PremiereDate,ProductionYear,SortName",
                                "SortOrder" to "Descending",
                                "Limit" to "200"
                            )
                        ).content.items
                    }.getOrDefault(emptyList())
                }

                val taggedEssentialItems = (dedicatedEssentialItems + matchingAlbumItems)
                    .distinctBy { it.id }
                    .filter { item ->
                        val hasGenreSpecificEssential = item.tags?.any { tag ->
                            tag.equals("ESSENTIAL:$genreName", ignoreCase = true) ||
                                    tag.equals("ESSENTIAL=$genreName", ignoreCase = true)
                        } == true
                        val inGenre = matchesGenreTag(item)
                        hasGenreSpecificEssential || (inGenre && resolveIsEssential(item.tags, item.id))
                    }

                val essentialAlbums = taggedEssentialItems.map { mapDtoToAlbum(it) }

                // 3. Derive Album Artists from albums in this genre
                val genreArtistIds = matchingAlbumItems
                    .flatMap { it.albumArtists.orEmpty() }
                    .map { it.id }
                    .distinct()
                    .take(16)

                val genreArtists = if (genreArtistIds.isNotEmpty()) {
                    currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "Ids" to genreArtistIds.joinToString(","),
                            "Fields" to "PrimaryImageAspectRatio"
                        )
                    ).content.items.map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        JellyfinArtist(
                            id = item.id,
                            name = item.name ?: "Artist",
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                        )
                    }
                } else {
                    emptyList()
                }

                // 4. Fetch Music Videos tagged GENRE:<genreName>
                val videosRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_VIDEO.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Genres,Tags",
                        "SortBy" to ItemSortBy.DATE_CREATED.serialName,
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to "150"
                    )
                ).content

                val genreVideos = videosRes.items.filter { matchesGenreTag(it) }.take(15).map { item ->
                    val hasImg = !item.imageTags.isNullOrEmpty()
                    val explicit = resolveIsExplicit(item)
                    JellyfinMusicVideo(
                        id = item.id,
                        title = item.name ?: "Music Video",
                        artist = cleanGenreText(item.artists?.joinToString(", ") ?: item.albumArtist),
                        year = item.productionYear?.toString() ?: "",
                        imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                        isExplicit = explicit
                    )
                }

                JellyfinGenreDetail(
                    genreName = genreName,
                    featuredBanners = featuredAlbumBanners,
                    playlists = regularPlaylists,
                    newReleases = newReleases,
                    essentialAlbums = essentialAlbums,
                    artists = genreArtists,
                    artistPlaylists = artistPlaylists,
                    musicVideos = genreVideos,
                    hitsByDecade = hitsByDecade,
                    hitsByYear = hitsByYear
                )
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching genre details for $genreName", e)
                empty
            }
        }
    suspend fun getRecommendedPlaylists(
        limit: Int = 15
    ): List<JellyfinHomeTopPick> =
        withContext(Dispatchers.IO) {
            if (LibrarySyncManager.isReady()) {
                val localPls = LibrarySyncManager.dao().getAllPlaylistsOnce()
                if (localPls.isNotEmpty()) {
                    val untagged = localPls.filter { pl ->
                        pl.tagsText.split("||").all { it.isBlank() }
                    }
                    if (untagged.isNotEmpty()) {
                        return@withContext untagged.shuffled().take(limit).mapNotNull { pl ->
                            runCatching {
                                val pid = UUID.fromString(pl.id)
                                JellyfinHomeTopPick(
                                    id = pid,
                                    title = pl.title,
                                    subtitle = "Playlist",
                                    overview = pl.overview,
                                    imageUrl = localCoverUrl(pid) ?: pl.imageUrl,
                                    songCount = pl.songCount,
                                    isFirst = false
                                )
                            }.getOrNull()
                        }
                    }
                }
            }
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,BackdropImageTags,Overview,Genres,Tags,ChildCount",
                        "SortBy" to ItemSortBy.SORT_NAME.serialName,
                        "SortOrder" to SortOrder.ASCENDING.serialName
                    )
                ).content

                val untaggedItems = result.items.filter { item ->
                    item.tags.isNullOrEmpty() || item.tags!!.all { it.isBlank() }
                }

                untaggedItems
                    .shuffled()
                    .take(limit)
                    .map { item ->
                        val primaryUrl = if (!item.imageTags.isNullOrEmpty()) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                        } else null
                        val cardUrl = if (!item.backdropImageTags.isNullOrEmpty()) {
                            "${currentApi.baseUrl}/Items/${item.id}/Images/Backdrop/0?api_key=$token"
                        } else primaryUrl

                        val rawSub = item.genres?.firstOrNull() ?: "Playlist"
                        val cleanSub = rawSub
                            .replace(blockedCuratorPrefix, "", ignoreCase = true)
                            .trim()
                            .ifEmpty { "Playlist" }

                        JellyfinHomeTopPick(
                            id = item.id,
                            title = item.name ?: "Playlist",
                            subtitle = cleanSub,
                            overview = SmartPlaylistSerializer.stripMetadata(item.overview),
                            imageUrl = localCoverUrl(item.id) ?: cardUrl,
                            songCount = item.childCount ?: 0,
                            isFirst = false
                        )
                    }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching Recommended Playlists", e)
                emptyList()
            }
        }

    suspend fun getHomeTopPicks(
        forceNetwork: Boolean = false
    ): List<JellyfinHomeTopPick> {
        val items = LocalSnapshotCache.getOrFetch(
            key = "home_top_picks",
            forceNetwork = forceNetwork
        ) {
            fetchHomeTopPicksFromNetwork()
        } ?: emptyList()

        return items
            .map { pick ->
                pick.copy(
                    overview = SmartPlaylistSerializer.stripMetadata(pick.overview),
                    imageUrl = localCoverUrl(pick.id) ?: pick.imageUrl
                )
            }
            .shuffled()
            .sortedByDescending { it.isFirst }
    }

    private suspend fun fetchHomeTopPicksFromNetwork(): List<JellyfinHomeTopPick> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Tags" to "TPFY",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,BackdropImageTags,Overview,Genres,Tags,ChildCount",
                        "SortBy" to ItemSortBy.SORT_NAME.serialName,
                        "SortOrder" to SortOrder.ASCENDING.serialName
                    )
                ).content

                val tpfyItems = result.items.filter { item ->
                    item.tags?.any { it == "TPFY" || it.equals("TPFY", ignoreCase = true) } == true
                }

                // Fallback when no playlists have the TPFY tag: use Favorite playlists, then newest/most-played playlists
                val candidateItems = if (tpfyItems.isNotEmpty()) {
                    tpfyItems
                } else {
                    val fallbackRes = currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                            "Recursive" to "true",
                            "EnableUserData" to "true",
                            "Fields" to "PrimaryImageAspectRatio,OfficialRating,BackdropImageTags,Overview,Genres,Tags,ChildCount,UserData",
                            "SortBy" to "IsFavoriteOrLiked,DateCreated,SortName",
                            "SortOrder" to SortOrder.DESCENDING.serialName,
                            "Limit" to "20"
                        )
                    ).content
                    fallbackRes.items
                        .filterNot { isHomeOnlyPlaylist(it.tags) }
                        .take(8)
                }

                // Shuffle randomly while keeping any playlist tagged "1st" pinned at the very front
                val sortedItems = candidateItems
                    .shuffled()
                    .sortedByDescending { item ->
                        item.tags?.any { it.equals("1st", ignoreCase = true) } == true
                    }

                sortedItems.map { item ->
                    val primaryUrl = if (!item.imageTags.isNullOrEmpty()) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token"
                    } else null
                    val cardUrl = if (!item.backdropImageTags.isNullOrEmpty()) {
                        "${currentApi.baseUrl}/Items/${item.id}/Images/Backdrop/0?api_key=$token"
                    } else primaryUrl

                    val cleanGenre = (item.genres?.firstOrNull() ?: "Made for You")
                        .replace(blockedCuratorPrefix, "", ignoreCase = true)
                        .trim()
                        .ifEmpty { "Made for You" }

                    JellyfinHomeTopPick(
                        id = item.id,
                        title = item.name ?: "Playlist",
                        subtitle = cleanGenre,
                        overview = SmartPlaylistSerializer.stripMetadata(item.overview),
                        imageUrl = localCoverUrl(item.id) ?: cardUrl,
                        songCount = item.childCount ?: 0,
                        isFirst = item.tags?.any { it.equals("1st", ignoreCase = true) } == true
                    )
                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching Home Top Picks", e)
                emptyList()
            }
        }
    suspend fun getRecentlyPlayedAlbums(
        limit: Int = 20,
        forceNetwork: Boolean = false
    ): List<JellyfinAlbum> =
        LocalSnapshotCache.getOrFetch(
            key = "home_recently_played_v2_$limit",
            forceNetwork = forceNetwork
        ) {
            fetchRecentlyPlayedAlbumsFromNetwork(limit)
        } ?: emptyList()

    private suspend fun fetchRecentlyPlayedAlbumsFromNetwork(
        limit: Int = 20
    ): List<JellyfinAlbum> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                // Fetch recently played audio tracks sorted by DatePlayed descending
                val playedTracksRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                        "Recursive" to "true",
                        "Filters" to "IsPlayed",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,Tags",
                        "SortBy" to ItemSortBy.DATE_PLAYED.serialName,
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to "80"
                    )
                ).content

                val cachedExplicitAlbumIds = if (LibrarySyncManager.isReady()) {
                    LibrarySyncManager.dao().getAllAlbumsOnce()
                        .filter { it.isExplicit }
                        .map { it.id.lowercase() }
                        .toSet()
                } else emptySet()

                val seenAlbumIds = mutableSetOf<UUID>()
                val recentAlbums = mutableListOf<JellyfinAlbum>()

                for (track in playedTracksRes.items) {
                    val albumId = track.albumId ?: continue
                    if (seenAlbumIds.add(albumId)) {
                        val explicit = resolveIsExplicit(track) ||
                                albumId.toString().lowercase() in cachedExplicitAlbumIds
                        recentAlbums.add(
                            JellyfinAlbum(
                                id = albumId,
                                title = track.album ?: track.name ?: "Unknown Album",
                                artist = track.albumArtist ?: track.artists?.firstOrNull() ?: "Unknown Artist",
                                imageUrl = "${currentApi.baseUrl}/Items/$albumId/Images/Primary?api_key=$token",
                                isExplicit = explicit
                            )
                        )
                        if (recentAlbums.size >= limit) break
                    }
                }

                recentAlbums
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching recently played albums", e)
                emptyList()
            }
        }
    suspend fun getStationsForYou(): List<JellyfinPlaylist> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,Tags,OfficialRating,ChildCount"
                    )
                ).content

                result.items
                    .filter { item ->
                        item.tags?.any { it.equals("SARS", ignoreCase = true) } == true
                    }
                    .shuffled()
                    .map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        JellyfinPlaylist(
                            id = item.id,
                            title = item.name ?: "Radio Station",
                            songCount = item.childCount ?: 0,
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                        )
                    }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching Stations for You", e)
                emptyList()
            }
        }
    suspend fun getMoodPlaylists(
        forceNetwork: Boolean = false
    ): List<JellyfinPlaylist> =
        LocalSnapshotCache.getOrFetch(
            key = "home_mood_playlists",
            forceNetwork = forceNetwork
        ) {
            fetchMoodPlaylistsFromNetwork()
        } ?: emptyList()

    private suspend fun fetchMoodPlaylistsFromNetwork(): List<JellyfinPlaylist> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,Tags,OfficialRating,ChildCount",
                        "SortBy" to ItemSortBy.SORT_NAME.serialName,
                        "SortOrder" to SortOrder.ASCENDING.serialName
                    )
                ).content

                result.items
                    .filter { item ->
                        item.tags?.any { it.equals("MOOD", ignoreCase = true) } == true
                    }
                    .map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        JellyfinPlaylist(
                            id = item.id,
                            title = item.name ?: "Mood Station",
                            songCount = item.childCount ?: 0,
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null
                        )
                    }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching Mood playlists", e)
                emptyList()
            }
        }
    suspend fun getMoreLikeRecentAlbum(
        recentAlbums: List<JellyfinAlbum>,
        excludeAlbumId: UUID? = null,
        slotKey: String = "slot_1",
        forceNetwork: Boolean = false
    ): JellyfinMoreLikeSection? =
        LocalSnapshotCache.getOrFetch(
            key = "home_more_like_$slotKey",
            forceNetwork = forceNetwork
        ) {
            fetchMoreLikeRecentAlbumFromNetwork(recentAlbums, excludeAlbumId)
        }

    private suspend fun fetchMoreLikeRecentAlbumFromNetwork(
        recentAlbums: List<JellyfinAlbum>,
        excludeAlbumId: UUID? = null
    ): JellyfinMoreLikeSection? =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""
            if (recentAlbums.isEmpty()) return@withContext null

            try {
                // Pick a recently played album (excluding any already shown above on Home)
                val candidates = recentAlbums
                    .filter { it.id != excludeAlbumId }
                    .take(6)
                    .shuffled()

                for (seed in candidates) {
                    val similarRes = currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Items/${seed.id}/Similar",
                        queryParameters = mapOf(
                            "UserId" to currentUserId.toString(),
                            "Fields" to "PrimaryImageAspectRatio,Tags,OfficialRating",
                            "Limit" to "15"
                        )
                    ).content

                    val mappedSimilar = similarRes.items
                        .filter { it.id != seed.id }
                        .map { item ->
                            val hasImg = !item.imageTags.isNullOrEmpty()
                            val explicit = resolveIsExplicit(item)
                            JellyfinAlbum(
                                id = item.id,
                                title = item.name ?: "Unknown Album",
                                artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                                imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                                isExplicit = explicit
                            )
                        }

                    if (mappedSimilar.isNotEmpty()) {
                        return@withContext JellyfinMoreLikeSection(
                            seedAlbum = seed,
                            similarAlbums = mappedSimilar
                        )
                    }
                }
                null
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching More Like album section", e)
                null
            }
        }
    suspend fun getRandomHomeEssentialGenreSection(
        limit: Int = 20
    ): JellyfinHomeEssentialGenreSection? =
        withContext(Dispatchers.IO) {
            if (LibrarySyncManager.isReady()) {
                val localAlbums = LibrarySyncManager.dao().getAllAlbumsOnce()
                if (localAlbums.isNotEmpty()) {
                    val candidates = localAlbums.filter { alb ->
                        val uid = runCatching { UUID.fromString(alb.id) }.getOrNull()
                        (uid != null && isAlbumEssentialOverride(uid, alb.isEssential)) || alb.isEssential
                    }.ifEmpty { localAlbums.filter { it.isFavorite } }

                    if (candidates.isNotEmpty()) {
                        val byGenre = linkedMapOf<String, MutableList<AlbumEntity>>()
                        val names = linkedMapOf<String, String>()
                        for (alb in candidates) {
                            val gs = alb.genresText.split("||").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Featured") }
                            for (g in gs) {
                                val k = g.lowercase()
                                names.putIfAbsent(k, g)
                                byGenre.getOrPut(k) { mutableListOf() }.add(alb)
                            }
                        }
                        if (byGenre.isNotEmpty()) {
                            val multi = byGenre.filterValues { it.size >= 2 }.keys.toList()
                            val chosenKey = (multi.ifEmpty { byGenre.keys.toList() }).random()
                            val mapped = byGenre[chosenKey].orEmpty().distinctBy { it.id }.shuffled().take(limit).mapNotNull { entity ->
                                runCatching {
                                    JellyfinAlbum(
                                        id = UUID.fromString(entity.id),
                                        title = entity.title,
                                        artist = entity.artistName,
                                        imageUrl = entity.imageUrl,
                                        isFavorite = entity.isFavorite,
                                        isEssential = true,
                                        isExplicit = entity.isExplicit
                                    )
                                }.getOrNull()
                            }
                            if (mapped.isNotEmpty()) {
                                return@withContext JellyfinHomeEssentialGenreSection(
                                    genreName = names[chosenKey] ?: chosenKey,
                                    albums = mapped
                                )
                            }
                        }
                    }
                }
            }
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                        "Recursive" to "true",
                        "EnableUserData" to "true",
                        "Tags" to "Essential",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Genres,Tags,UserData",
                        "Limit" to "300"
                    )
                ).content

                val taggedEssentialItems = result.items.filter { resolveIsEssential(it.tags) }

                // Fallback when no albums are tagged "Essential": use Favorite albums, then Most-Played / Library albums
                val candidateAlbums = if (taggedEssentialItems.isNotEmpty()) {
                    taggedEssentialItems
                } else {
                    val favRes = currentApi.get<BaseItemDtoQueryResult>(
                        pathTemplate = "/Users/$currentUserId/Items",
                        queryParameters = mapOf(
                            "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                            "Recursive" to "true",
                            "EnableUserData" to "true",
                            "Filters" to "IsFavorite",
                            "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Genres,Tags,UserData",
                            "Limit" to "100"
                        )
                    ).content.items

                    favRes.ifEmpty {
                        currentApi.get<BaseItemDtoQueryResult>(
                            pathTemplate = "/Users/$currentUserId/Items",
                            queryParameters = mapOf(
                                "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                                "Recursive" to "true",
                                "EnableUserData" to "true",
                                "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Genres,Tags,UserData",
                                "SortBy" to "PlayCount,Random",
                                "SortOrder" to SortOrder.DESCENDING.serialName,
                                "Limit" to "100"
                            )
                        ).content.items
                    }
                }

                if (candidateAlbums.isEmpty()) return@withContext null

                // Group albums by their genre (preserving original casing)
                val byGenreKey = linkedMapOf<String, MutableList<org.jellyfin.sdk.model.api.BaseItemDto>>()
                val displayNames = linkedMapOf<String, String>()

                for (item in candidateAlbums) {
                    val genres = resolveItemGenres(item).ifEmpty { listOf("Featured") }
                    for (g in genres) {
                        val key = g.trim().lowercase()
                        if (key.isEmpty()) continue
                        displayNames.putIfAbsent(key, g.trim())
                        byGenreKey.getOrPut(key) { mutableListOf() }.add(item)
                    }
                }

                if (byGenreKey.isEmpty()) return@withContext null

                // Prefer genres with at least 2 albums, fallback to any genre with >= 1
                val multiAlbumGenres = byGenreKey.filterValues { it.size >= 2 }.keys.toList()
                val chosenKey = (multiAlbumGenres.ifEmpty { byGenreKey.keys.toList() }).random()
                val chosenGenreName = displayNames[chosenKey] ?: chosenKey

                val mappedAlbums = byGenreKey[chosenKey]
                    .orEmpty()
                    .distinctBy { it.id }
                    .shuffled()
                    .take(limit)
                    .map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        val explicit = resolveIsExplicit(item)
                        JellyfinAlbum(
                            id = item.id,
                            title = item.name ?: "Unknown Album",
                            artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isFavorite = item.userData?.isFavorite == true,
                            isEssential = resolveIsEssential(item.tags),
                            isExplicit = explicit
                        )
                    }

                if (mappedAlbums.isEmpty()) null
                else JellyfinHomeEssentialGenreSection(
                    genreName = chosenGenreName,
                    albums = mappedAlbums
                )
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching random Home Essential Genre section", e)
                null
            }
        }

    suspend fun getNewReleasesForYou(
        limit: Int = 20,
        forceNetwork: Boolean = false
    ): List<JellyfinAlbum> =
        LocalSnapshotCache.getOrFetch(
            key = "home_new_releases_release_date_$limit",
            forceNetwork = forceNetwork
        ) {
            fetchNewReleasesForYouFromNetwork(limit)
        } ?: emptyList()

    private suspend fun fetchNewReleasesForYouFromNetwork(
        limit: Int = 20
    ): List<JellyfinAlbum> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,PremiereDate,Tags",
                        "SortBy" to "PremiereDate,ProductionYear,SortName",
                        "SortOrder" to SortOrder.DESCENDING.serialName,
                        "Limit" to limit.toString()
                    )
                ).content

                result.items.map { item ->
                    val hasImg = !item.imageTags.isNullOrEmpty()
                    val explicit = resolveIsExplicit(item)
                    JellyfinAlbum(
                        id = item.id,
                        title = item.name ?: "Unknown Album",
                        artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                        imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                        isExplicit = explicit
                    )
                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching New Releases for You", e)
                emptyList()
            }
        }
    suspend fun getRandomHomeGenreSection(
        excludeGenreName: String? = null
    ): JellyfinHomeGenreSection? =
        withContext(Dispatchers.IO) {
            if (LibrarySyncManager.isReady()) {
                val dao = LibrarySyncManager.dao()
                val localAlbums = dao.getAllAlbumsOnce()
                val localPlaylists = dao.getAllPlaylistsOnce()
                if (localAlbums.isNotEmpty()) {
                    val genres = getMusicGenres(forceNetwork = false)
                        .filterNot { excludeGenreName != null && it.name.equals(excludeGenreName, ignoreCase = true) }
                        .shuffled()
                    for (genre in genres) {
                        val albumItems = localAlbums.filter { alb ->
                            alb.genresText.split("||").any { it.trim().equals(genre.name, ignoreCase = true) }
                        }.take(20).mapNotNull { entity ->
                            runCatching {
                                JellyfinHomeGenreItem(
                                    id = UUID.fromString(entity.id),
                                    title = entity.title,
                                    subtitle = entity.artistName,
                                    imageUrl = entity.imageUrl,
                                    isPlaylist = false,
                                    isExplicit = entity.isExplicit
                                )
                            }.getOrNull()
                        }
                        val playlistItems = localPlaylists.filter { pl ->
                            val tags = pl.tagsText.split("||").filter { it.isNotBlank() }
                            !isHomeOnlyPlaylist(tags) && extractTagGenres(tags).any { it.equals(genre.name, ignoreCase = true) }
                        }.take(15).mapNotNull { pl ->
                            runCatching {
                                val pid = UUID.fromString(pl.id)
                                JellyfinHomeGenreItem(
                                    id = pid,
                                    title = pl.title,
                                    subtitle = genre.name,
                                    imageUrl = localCoverUrl(pid) ?: pl.imageUrl,
                                    isPlaylist = true,
                                    songCount = pl.songCount
                                )
                            }.getOrNull()
                        }
                        val combined = (albumItems + playlistItems).shuffled()
                        if (combined.size >= 2) {
                            return@withContext JellyfinHomeGenreSection(
                                genreName = genre.name,
                                items = combined.take(16)
                            )
                        }
                    }
                }
            }
            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""

            try {
                // Fetch available genres in the user's library, excluding any already shown, and shuffle them
                val genres = getMusicGenres()
                    .filterNot { excludeGenreName != null && it.name.equals(excludeGenreName, ignoreCase = true) }
                    .shuffled()

                val allAlbumsForGenre = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,Genres,Tags",
                        "Limit" to "500"
                    )
                ).content.items

                val allPlaylistsForGenre = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,Genres,Tags,ChildCount",
                        "Limit" to "200"
                    )
                ).content.items

                for (genre in genres) {
                    val matchingAlbums = allAlbumsForGenre.filter { item ->
                        resolveItemGenres(item).any { it.equals(genre.name, ignoreCase = true) }
                    }.take(20)

                    val matchingPlaylists = allPlaylistsForGenre.filter { item ->
                        !isHomeOnlyPlaylist(item.tags) &&
                                resolveItemGenres(item).any { it.equals(genre.name, ignoreCase = true) }
                    }.take(15)

                    val albumItems = matchingAlbums.map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        val explicit = resolveIsExplicit(item)
                        JellyfinHomeGenreItem(
                            id = item.id,
                            title = item.name ?: "Unknown Album",
                            subtitle = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isPlaylist = false,
                            isExplicit = explicit
                        )
                    }

                    val playlistItems = matchingPlaylists.map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        val cleanSub = (resolveItemGenres(item).firstOrNull() ?: genre.name)
                            .replace(blockedCuratorPrefix, "", ignoreCase = true)
                            .trim()
                            .ifEmpty { genre.name }
                        JellyfinHomeGenreItem(
                            id = item.id,
                            title = item.name ?: "Playlist",
                            subtitle = cleanSub,
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isPlaylist = true,
                            songCount = item.childCount ?: 0
                        )
                    }

                    val combined = (albumItems + playlistItems).shuffled()
                    if (combined.size >= 2) {
                        return@withContext JellyfinHomeGenreSection(
                            genreName = genre.name,
                            items = combined.take(16)
                        )
                    }
                }
                null
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching random Home genre section", e)
                null
            }
        }
    suspend fun getRandomDecadeSection(
        excludeDecadeLabel: String? = null
    ): JellyfinDecadeSection? =
        withContext(Dispatchers.IO) {
            if (LibrarySyncManager.isReady()) {
                val localAlbums = LibrarySyncManager.dao().getAllAlbumsOnce()
                if (localAlbums.isNotEmpty()) {
                    val yearRegex = Regex("""\b(19\d{2}|20\d{2})\b""")
                    val byDecadeLocal = localAlbums
                        .mapNotNull { alb ->
                            val yr = yearRegex.find(alb.genreAndYear)?.groupValues?.getOrNull(1)?.toIntOrNull()
                                ?: yearRegex.find(alb.releaseDateText.orEmpty())?.groupValues?.getOrNull(1)?.toIntOrNull()
                            if (yr != null && yr >= 1960) "${(yr / 10) * 10}s" to alb else null
                        }
                        .groupBy({ it.first }, { it.second })
                        .filterKeys { excludeDecadeLabel == null || !it.equals(excludeDecadeLabel, ignoreCase = true) }
                        .filterValues { it.size >= 2 }

                    if (byDecadeLocal.isNotEmpty()) {
                        val preferred = byDecadeLocal.keys.filter { it != "2020s" }
                        val chosenDecade = (preferred.ifEmpty { byDecadeLocal.keys.toList() }).random()
                        val mapped = byDecadeLocal[chosenDecade]!!.shuffled().take(16).mapNotNull { entity ->
                            runCatching {
                                JellyfinAlbum(
                                    id = UUID.fromString(entity.id),
                                    title = entity.title,
                                    artist = entity.artistName,
                                    imageUrl = entity.imageUrl,
                                    isFavorite = entity.isFavorite,
                                    isExplicit = entity.isExplicit
                                )
                            }.getOrNull()
                        }
                        if (mapped.size >= 2) {
                            return@withContext JellyfinDecadeSection(decadeLabel = chosenDecade, albums = mapped)
                        }
                    }
                }
            }

            val currentApi = api ?: return@withContext null
            val currentUserId = userId ?: return@withContext null
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.MUSIC_ALBUM.serialName,
                        "Recursive" to "true",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,ProductionYear,Tags",
                        "Limit" to "250"
                    )
                ).content

                val byDecade = result.items
                    .filter { it.productionYear != null && it.productionYear!! >= 1960 }
                    .groupBy { item ->
                        val decadeStart = (item.productionYear!! / 10) * 10
                        "${decadeStart}s"
                    }
                    .filterKeys { excludeDecadeLabel == null || !it.equals(excludeDecadeLabel, ignoreCase = true) }
                    .filterValues { it.size >= 2 }

                if (byDecade.isEmpty()) return@withContext null

                // Pick a random decade (preferring classic decades like 2010s/2000s/1990s when present)
                val preferred = byDecade.keys.filter { it != "2020s" }
                val chosenDecade = (preferred.ifEmpty { byDecade.keys.toList() }).random()

                val albums = byDecade[chosenDecade]!!
                    .shuffled()
                    .take(16)
                    .map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        val explicit = resolveIsExplicit(item)
                        JellyfinAlbum(
                            id = item.id,
                            title = item.name ?: "Unknown Album",
                            artist = item.albumArtist ?: item.artists?.firstOrNull() ?: "Unknown Artist",
                            imageUrl = if (hasImg) "${currentApi.baseUrl}/Items/${item.id}/Images/Primary?api_key=$token" else null,
                            isExplicit = explicit
                        )
                    }

                JellyfinDecadeSection(
                    decadeLabel = chosenDecade,
                    albums = albums
                )
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching Decade section", e)
                null
            }
        }
    suspend fun getRadioStations(
        forceNetwork: Boolean = false
    ): List<PlayingTrack> =
        LocalSnapshotCache.getOrFetch(
            key = "radio_stations",
            forceNetwork = forceNetwork
        ) {
            fetchRadioStationsFromNetwork()
        } ?: emptyList()

    private suspend fun fetchRadioStationsFromNetwork(): List<PlayingTrack> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            try {
                val result = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "Recursive" to "true",
                        "Tags" to "RADIO",
                        "Fields" to "PrimaryImageAspectRatio,OfficialRating,Tags,Overview",
                        "SortBy" to ItemSortBy.SORT_NAME.serialName,
                        "SortOrder" to SortOrder.ASCENDING.serialName
                    )
                ).content

                result.items
                    .filter { item ->
                        item.tags?.any { it == "RADIO" || it.equals("RADIO", ignoreCase = true) } == true
                    }
                    .map { item ->
                        val hasImg = !item.imageTags.isNullOrEmpty()
                        val artId = if (hasImg) item.id else (item.albumId ?: item.id)
                        val imageUrl = if (hasImg || item.albumId != null) {
                            "${currentApi.baseUrl}/Items/$artId/Images/Primary?api_key=$token"
                        } else null

                        PlayingTrack(
                            id = item.id,
                            title = item.name ?: "Radio Station",
                            artist = item.overview?.takeIf { it.isNotBlank() } ?: "Live Radio",
                            albumTitle = "Radio",
                            imageUrl = imageUrl,
                            isLossless = false
                        )
                    }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error fetching Radio stations", e)
                emptyList()
            }
        }
    suspend fun addItemsToPlaylist(
        playlistId: UUID,
        itemIds: List<UUID>
    ): Boolean =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext false
            val currentUserId = userId ?: return@withContext false
            val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext false
            val token = currentApi.accessToken ?: return@withContext false
            if (itemIds.isEmpty()) return@withContext false

            try {
                val idsParam = itemIds.joinToString(",")
                val endpoint = "$baseUrl/Playlists/$playlistId/Items?ids=$idsParam&userId=$currentUserId"
                val url = java.net.URL(endpoint)
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("Authorization", "MediaBrowser Token=\"$token\"")
                    setRequestProperty("Accept", "application/json")
                    doOutput = true
                    setFixedLengthStreamingMode(0)
                }
                val code = conn.responseCode
                conn.disconnect()

                if (code in 200..299) {
                    appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        ?.edit { putLong("playlist_updated_$playlistId", System.currentTimeMillis()) }
                    // Refresh cached playlist detail and playlist list so song count updates immediately
                    getPlaylistDetails(playlistId, forceNetwork = true)
                    val updatedPlaylists = getPlaylists(forceNetwork = true)
                    if (LibrarySyncManager.isReady() && updatedPlaylists.isNotEmpty()) {
                        LibrarySyncManager.dao().upsertPlaylists(
                            updatedPlaylists.map {
                                PlaylistEntity(
                                    id = it.id.toString(),
                                    title = it.title,
                                    songCount = it.songCount,
                                    imageUrl = it.imageUrl
                                )
                            }
                        )
                    }
                    true
                } else {
                    android.util.Log.e("JellyfinManager", "addItemsToPlaylist failed HTTP $code")
                    false
                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error adding items to playlist", e)
                false
            }
        }

    suspend fun createPlaylistWithItems(
        name: String,
        itemIds: List<UUID>,
        coverImageBytes: ByteArray? = null
    ): Boolean =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext false
            val currentUserId = userId ?: return@withContext false
            val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext false
            val token = currentApi.accessToken ?: return@withContext false
            val cleanName = name.trim()
            if (cleanName.isEmpty()) return@withContext false

            try {
                val encodedName = java.net.URLEncoder.encode(cleanName, "UTF-8")
                val idsParam = itemIds.joinToString(",")
                val endpoint = buildString {
                    append("$baseUrl/Playlists?Name=$encodedName&UserId=$currentUserId&MediaType=Audio")
                    if (idsParam.isNotEmpty()) append("&Ids=$idsParam")
                }
                val url = java.net.URL(endpoint)
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    val authHeader = buildMediaBrowserAuthHeader(token)
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("X-Emby-Authorization", authHeader)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Accept", "application/json")
                    doOutput = true
                    setFixedLengthStreamingMode(0)
                }
                val code = conn.responseCode
                val respBody = if (code in 200..299) {
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } else null
                conn.disconnect()

                if (code in 200..299) {
                    val rawId = respBody?.let {
                        runCatching { org.json.JSONObject(it).optString("Id").trim() }.getOrNull()
                    }.orEmpty()
                    val parsedFromResp = if (rawId.length == 32 && !rawId.contains("-")) {
                        runCatching {
                            UUID.fromString(
                                "${rawId.substring(0, 8)}-${rawId.substring(8, 12)}-${rawId.substring(12, 16)}-${rawId.substring(16, 20)}-${rawId.substring(20)}"
                            )
                        }.getOrNull()
                    } else if (rawId.isNotEmpty()) {
                        runCatching { UUID.fromString(rawId) }.getOrNull()
                    } else null

                    var updatedPlaylists = getPlaylists(forceNetwork = true)
                    val newPlaylistId = parsedFromResp
                        ?: runCatching {
                            currentApi.get<BaseItemDtoQueryResult>(
                                pathTemplate = "/Users/$currentUserId/Items",
                                queryParameters = mapOf(
                                    "IncludeItemTypes" to BaseItemKind.PLAYLIST.serialName,
                                    "Recursive" to "true",
                                    "SortBy" to ItemSortBy.DATE_CREATED.serialName,
                                    "SortOrder" to SortOrder.DESCENDING.serialName,
                                    "Limit" to "10"
                                )
                            ).content.items.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }?.id
                        }.getOrNull()
                        ?: updatedPlaylists.lastOrNull { it.title.equals(cleanName, ignoreCase = true) }?.id

                    if (newPlaylistId != null && coverImageBytes != null && coverImageBytes.isNotEmpty()) {
                        // Save locally as JPEG (matching createOrUpdateUserPlaylist) so it renders immediately
                        val savedLocalFile = runCatching {
                            appContext?.let { ctx ->
                                val dir = java.io.File(ctx.filesDir, "playlist_covers").apply { mkdirs() }
                                dir.listFiles { f -> f.name.startsWith("$newPlaylistId") }?.forEach { it.delete() }
                                val file = java.io.File(dir, "${newPlaylistId}_${System.currentTimeMillis()}.jpg")
                                val bmp = android.graphics.BitmapFactory.decodeByteArray(coverImageBytes, 0, coverImageBytes.size)
                                if (bmp != null) {
                                    file.outputStream().use { out -> bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out) }
                                    bmp.recycle()
                                } else {
                                    file.writeBytes(coverImageBytes)
                                }
                                file
                            }
                        }.getOrNull()

                        val uploadBytes = savedLocalFile?.readBytes() ?: coverImageBytes
                        val contentType = if (savedLocalFile != null) "image/jpeg" else "image/png"

                        // Upload to Jellyfin server
                        runCatching {
                            val base64Bytes = android.util.Base64.encodeToString(uploadBytes, android.util.Base64.NO_WRAP)
                                .toByteArray(Charsets.UTF_8)
                            val imgConn = (java.net.URL("$baseUrl/Items/$newPlaylistId/Images/Primary").openConnection() as java.net.HttpURLConnection).apply {
                                requestMethod = "POST"
                                connectTimeout = 8_000
                                readTimeout = 12_000
                                val authHeader = buildMediaBrowserAuthHeader(token)
                                setRequestProperty("X-Emby-Token", token)
                                setRequestProperty("X-Emby-Authorization", authHeader)
                                setRequestProperty("Authorization", authHeader)
                                setRequestProperty("Content-Type", contentType)
                                setRequestProperty("Accept", "*/*")
                                setFixedLengthStreamingMode(base64Bytes.size)
                                doOutput = true
                            }
                            imgConn.outputStream.use { it.write(base64Bytes) }
                            val imgCode = imgConn.responseCode
                            if (imgCode !in 200..299) {
                                android.util.Log.e("JellyfinManager", "Replay cover upload HTTP $imgCode")
                            }
                            imgConn.disconnect()
                        }

                        // Refresh playlists list so localCoverUrl(newPlaylistId) is picked up
                        updatedPlaylists = getPlaylists(forceNetwork = true)
                    }

                    if (LibrarySyncManager.isReady() && updatedPlaylists.isNotEmpty()) {
                        LibrarySyncManager.dao().upsertPlaylists(
                            updatedPlaylists.map {
                                PlaylistEntity(
                                    id = it.id.toString(),
                                    title = it.title,
                                    songCount = it.songCount,
                                    imageUrl = localCoverUrl(it.id) ?: it.imageUrl
                                )
                            }
                        )
                        LibrarySyncManager.notifyPlaylistsChanged()
                    }
                    true
                } else {
                    android.util.Log.e("JellyfinManager", "createPlaylistWithItems failed HTTP $code")
                    false
                }
            } catch (e: Throwable) {
                android.util.Log.e("JellyfinManager", "Error creating playlist", e)
                false
            }
        }
    suspend fun getInstantMixTracks(
        seedItemId: UUID,
        limit: Int = 25
    ): List<PlayingTrack> =
        withContext(Dispatchers.IO) {
            val currentApi = api ?: return@withContext emptyList()
            val currentUserId = userId ?: return@withContext emptyList()
            val token = currentApi.accessToken ?: ""

            fun mapItemsToTracks(items: List<org.jellyfin.sdk.model.api.BaseItemDto>): List<PlayingTrack> {
                return items
                    .filter { it.id != seedItemId }
                    .map { item ->
                        val source = item.mediaSources?.firstOrNull()
                        val audioStream = source?.mediaStreams?.firstOrNull {
                            it.type == org.jellyfin.sdk.model.api.MediaStreamType.AUDIO
                        }
                        val (lossless, qualityLabel) = formatAudioQuality(
                            container = source?.container,
                            codec = audioStream?.codec,
                            profile = audioStream?.profile,
                            channelLayout = audioStream?.channelLayout,
                            channels = audioStream?.channels,
                            bitDepth = audioStream?.bitDepth,
                            sampleRate = audioStream?.sampleRate,
                            bitRate = audioStream?.bitRate
                        )
                        val trackExplicit = resolveIsExplicit(item)
                        val artId = item.albumId ?: item.id
                        val artUrl = "${currentApi.baseUrl}/Items/$artId/Images/Primary?api_key=$token"

                        PlayingTrack(
                            id = item.id,
                            title = item.name ?: "Unknown Track",
                            artist = formatArtistList(item.artists).ifEmpty { item.albumArtist ?: "Unknown Artist" },
                            albumTitle = item.album ?: "Station",
                            imageUrl = artUrl,
                            isLossless = lossless,
                            losslessLabel = qualityLabel,
                            isExplicit = trackExplicit
                        )
                    }
            }

            val queryParams = mapOf(
                "UserId" to currentUserId.toString(),
                "Fields" to "MediaSources,OfficialRating,Tags,PrimaryImageAspectRatio",
                "Limit" to limit.toString()
            )

            // 1. Try Jellyfin's dedicated /Songs/{id}/InstantMix endpoint first
            val songMix = runCatching {
                currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Songs/$seedItemId/InstantMix",
                    queryParameters = queryParams
                ).content.items
            }.getOrNull().orEmpty()

            if (songMix.isNotEmpty()) {
                return@withContext mapItemsToTracks(songMix)
            }

            // 2. Fallback to generic /Items/{id}/InstantMix (works for albums, artists, playlists)
            val itemMix = runCatching {
                currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Items/$seedItemId/InstantMix",
                    queryParameters = queryParams
                ).content.items
            }.getOrNull().orEmpty()

            if (itemMix.isNotEmpty()) {
                return@withContext mapItemsToTracks(itemMix)
            }

            // 3. Final fallback: random tracks from the user's library if InstantMix is empty
            return@withContext runCatching {
                val randomRes = currentApi.get<BaseItemDtoQueryResult>(
                    pathTemplate = "/Users/$currentUserId/Items",
                    queryParameters = mapOf(
                        "IncludeItemTypes" to BaseItemKind.AUDIO.serialName,
                        "Recursive" to "true",
                        "Fields" to "MediaSources,OfficialRating,Tags,PrimaryImageAspectRatio",
                        "SortBy" to "Random",
                        "Limit" to limit.toString()
                    )
                ).content.items
                mapItemsToTracks(randomRes)
            }.getOrDefault(emptyList())
        }

    private fun buildMediaBrowserAuthHeader(token: String): String {
        val clientName = api?.clientInfo?.name ?: "Lunar Music"
        val clientVersion = api?.clientInfo?.version ?: "1.0.0"
        val deviceName = api?.deviceInfo?.name ?: android.os.Build.MODEL
        val deviceId = api?.deviceInfo?.id ?: "lunar-music-android"
        return """MediaBrowser Client="$clientName", Device="$deviceName", DeviceId="$deviceId", Version="$clientVersion", Token="$token""""
    }

    private fun postSessionJson(path: String, jsonBody: String) {
        val currentApi = api ?: return
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return
        val token = currentApi.accessToken ?: return

        runCatching {
            val url = java.net.URL("$baseUrl$path")
            val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "POST"
                val authHeader = buildMediaBrowserAuthHeader(token)
                setRequestProperty("X-Emby-Token", token)
                setRequestProperty("X-Emby-Authorization", authHeader)
                setRequestProperty("Authorization", authHeader)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                doOutput = true
            }
            conn.outputStream.use { os ->
                os.write(jsonBody.toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = conn.errorStream?.bufferedReader()?.readText()
                android.util.Log.w("JellyfinManager", "Session report $path HTTP $code: $err")
            }
            conn.disconnect()
        }.onFailure { e ->
            android.util.Log.e("JellyfinManager", "Failed session report $path", e)
        }
    }

    private val resolvedMediaSourceIds = mutableMapOf<UUID, String>()

    suspend fun reportPlaybackStart(
        itemId: UUID,
        playSessionId: String,
        positionMs: Long = 0L,
        isPaused: Boolean = false,
        canSeek: Boolean = true
    ) = withContext(Dispatchers.IO) {
        val currentApi = api
        val currentUserId = userId
        val baseUrl = currentApi?.baseUrl?.trimEnd('/')
        val token = currentApi?.accessToken

        var officialMediaSourceId = itemId.toString().replace("-", "")

        // Call /Items/{id}/PlaybackInfo first just like Symfonium so Jellyfin registers NowPlayingItem on the session
        if (baseUrl != null && token != null && currentUserId != null) {
            runCatching {
                val url = java.net.URL("$baseUrl/Items/$itemId/PlaybackInfo?UserId=$currentUserId")
                val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    val authHeader = buildMediaBrowserAuthHeader(token)
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("X-Emby-Authorization", authHeader)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Accept", "application/json")
                    doOutput = true
                }
                conn.outputStream.use { os ->
                    os.write("""{"UserId":"$currentUserId","AutoOpenLiveStream":false}""".toByteArray(Charsets.UTF_8))
                }
                if (conn.responseCode in 200..299) {
                    val resp = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val sources = org.json.JSONObject(resp).optJSONArray("MediaSources")
                    val firstId = sources?.optJSONObject(0)?.optString("Id")?.takeIf { it.isNotBlank() }
                    if (firstId != null) {
                        officialMediaSourceId = firstId
                        resolvedMediaSourceIds[itemId] = firstId
                    }
                }
                conn.disconnect()
            }
        }

        val ticks = positionMs.coerceAtLeast(0L) * 10_000L
        val body = """
            {
              "ItemId": "$itemId",
              "MediaSourceId": "$officialMediaSourceId",
              "PlaySessionId": "$playSessionId",
              "PositionTicks": $ticks,
              "IsPaused": $isPaused,
              "IsMuted": false,
              "CanSeek": $canSeek,
              "PlayMethod": "DirectStream"
            }
        """.trimIndent()
        postSessionJson("/Sessions/Playing", body)
    }

    suspend fun reportPlaybackProgress(
        itemId: UUID,
        playSessionId: String,
        positionMs: Long,
        isPaused: Boolean,
        eventName: String = "timeupdate"
    ) = withContext(Dispatchers.IO) {
        val ticks = positionMs.coerceAtLeast(0L) * 10_000L
        val mediaSourceId = resolvedMediaSourceIds[itemId] ?: itemId.toString().replace("-", "")
        val body = """
            {
              "ItemId": "$itemId",
              "MediaSourceId": "$mediaSourceId",
              "PlaySessionId": "$playSessionId",
              "PositionTicks": $ticks,
              "IsPaused": $isPaused,
              "IsMuted": false,
              "CanSeek": true,
              "PlayMethod": "DirectStream",
              "EventName": "$eventName"
            }
        """.trimIndent()
        postSessionJson("/Sessions/Playing/Progress", body)
    }

    private const val OFFLINE_SCROBBLES_KEY = "pending_offline_scrobbles_v1"

    fun queueOfflineScrobble(itemId: UUID, playedAtUtcIso: String = java.time.Instant.now().toString()) {
        val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return
        synchronized(this) {
            val arr = runCatching {
                org.json.JSONArray(prefs.getString(OFFLINE_SCROBBLES_KEY, "[]"))
            }.getOrElse { org.json.JSONArray() }
            arr.put(
                org.json.JSONObject().apply {
                    put("itemId", itemId.toString())
                    put("playedAt", playedAtUtcIso)
                }
            )
            prefs.edit { putString(OFFLINE_SCROBBLES_KEY, arr.toString()) }
        }
    }

    suspend fun flushOfflineScrobbles() = withContext(Dispatchers.IO) {
        val currentApi = api ?: return@withContext
        val currentUserId = userId ?: return@withContext
        val baseUrl = currentApi.baseUrl?.trimEnd('/') ?: return@withContext
        val token = currentApi.accessToken ?: return@withContext
        val prefs = appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) ?: return@withContext

        val raw = prefs.getString(OFFLINE_SCROBBLES_KEY, null) ?: return@withContext
        val arr = runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return@withContext
        if (arr.length() == 0) return@withContext

        val remaining = org.json.JSONArray()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val itemIdStr = obj.optString("itemId").takeIf { it.isNotBlank() } ?: continue
            val playedAt = obj.optString("playedAt").takeIf { it.isNotBlank() }
                ?: java.time.Instant.now().toString()

            val ok = runCatching {
                val encodedDate = java.net.URLEncoder.encode(playedAt, "UTF-8")
                val conn = (java.net.URL("$baseUrl/Users/$currentUserId/PlayedItems/$itemIdStr?datePlayed=$encodedDate").openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "POST"
                    val authHeader = buildMediaBrowserAuthHeader(token)
                    setRequestProperty("X-Emby-Token", token)
                    setRequestProperty("X-Emby-Authorization", authHeader)
                    setRequestProperty("Authorization", authHeader)
                    setRequestProperty("Accept", "application/json")
                    doOutput = true
                    setFixedLengthStreamingMode(0)
                }
                val code = conn.responseCode
                conn.disconnect()
                code in 200..299
            }.getOrDefault(false)

            if (!ok) {
                remaining.put(obj)
            }
        }

        synchronized(this) {
            if (remaining.length() == 0) {
                prefs.edit { remove(OFFLINE_SCROBBLES_KEY) }
            } else {
                prefs.edit { putString(OFFLINE_SCROBBLES_KEY, remaining.toString()) }
            }
        }
    }

    suspend fun reportPlaybackStopped(
        itemId: UUID,
        playSessionId: String,
        positionMs: Long,
        countedAsPlay: Boolean = false
    ) = withContext(Dispatchers.IO) {
        if (countedAsPlay) {
            SmartPlaylistEvaluator.recordTrackPlayed(itemId)
        }
        if (PlayerManager.isOffline || !isCurrentServerReachable(timeoutMs = 1500)) {
            if (countedAsPlay) {
                queueOfflineScrobble(itemId)
            }
            return@withContext
        }
        val ticks = positionMs.coerceAtLeast(0L) * 10_000L
        val mediaSourceId = resolvedMediaSourceIds.remove(itemId) ?: itemId.toString().replace("-", "")
        val body = """
            {
              "ItemId": "$itemId",
              "MediaSourceId": "$mediaSourceId",
              "PlaySessionId": "$playSessionId",
              "PositionTicks": $ticks
            }
        """.trimIndent()
        postSessionJson("/Sessions/Playing/Stopped", body)
    }
}
fun formatArtistList(artists: List<String>?): String {
    val clean = artists?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    return when (clean.size) {
        0 -> ""
        1 -> clean[0]
        2 -> "${clean[0]} & ${clean[1]}"
        else -> "${clean.dropLast(1).joinToString(", ")} & ${clean.last()}"
    }
}

fun formatArtistString(rawArtist: String?): String {
    if (rawArtist.isNullOrBlank()) return ""
    val parts = rawArtist.split(",", "&").map { it.trim() }.filter { it.isNotEmpty() }
    return formatArtistList(parts)
}



