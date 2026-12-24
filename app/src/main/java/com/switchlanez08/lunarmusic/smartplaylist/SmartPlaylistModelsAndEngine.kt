package com.switchlanez08.lunarmusic

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class SmartMatchMode(val label: String) {
    ALL("All"),
    ANY("Any")
}

enum class SmartSortBy(val label: String) {
    RANDOM("Random"),
    TOP_TRACKS("Top Tracks Rank"),
    RECENTLY_ADDED("Recently Added"),
    OLDEST_ADDED("Oldest Added"),
    MOST_PLAYED("Most Played"),
    LEAST_PLAYED("Least Played"),
    RECENTLY_PLAYED("Recently Played"),
    FAVORITE_DATE("Favorites First"),
    DURATION("Duration"),
    TRACK_NUMBER("Track Number"),
    TITLE_AZ("Title A–Z"),
    ARTIST_AZ("Artist A–Z")
}

enum class SmartRuleField(
    val label: String,
    val operators: List<SmartRuleOperator>,
    val valueKind: SmartValueKind
) {
    ARTIST(
        "Artist",
        listOf(SmartRuleOperator.CONTAINS, SmartRuleOperator.IS, SmartRuleOperator.IS_NOT, SmartRuleOperator.DOES_NOT_CONTAIN),
        SmartValueKind.TEXT
    ),
    GENRE(
        "Genre",
        listOf(SmartRuleOperator.CONTAINS, SmartRuleOperator.IS, SmartRuleOperator.IS_NOT, SmartRuleOperator.DOES_NOT_CONTAIN),
        SmartValueKind.TEXT
    ),
    ALBUM(
        "Album",
        listOf(SmartRuleOperator.CONTAINS, SmartRuleOperator.IS, SmartRuleOperator.IS_NOT, SmartRuleOperator.DOES_NOT_CONTAIN),
        SmartValueKind.TEXT
    ),
    TITLE(
        "Song Title",
        listOf(SmartRuleOperator.CONTAINS, SmartRuleOperator.IS, SmartRuleOperator.IS_NOT, SmartRuleOperator.DOES_NOT_CONTAIN),
        SmartValueKind.TEXT
    ),
    TAG(
        "Tag",
        listOf(SmartRuleOperator.CONTAINS, SmartRuleOperator.IS, SmartRuleOperator.IS_NOT, SmartRuleOperator.DOES_NOT_CONTAIN),
        SmartValueKind.TEXT
    ),
    POPULAR(
        "Popular",
        listOf(SmartRuleOperator.IS),
        SmartValueKind.BOOLEAN
    ),
    MOOD(
        "Mood",
        listOf(SmartRuleOperator.IS, SmartRuleOperator.CONTAINS, SmartRuleOperator.IS_NOT, SmartRuleOperator.DOES_NOT_CONTAIN),
        SmartValueKind.TEXT
    ),
    TOP_TRACKS(
        "Top Tracks Rank",
        listOf(
            SmartRuleOperator.HAS_ANY,
            SmartRuleOperator.LESS_THAN,
            SmartRuleOperator.IS,
            SmartRuleOperator.GREATER_THAN,
            SmartRuleOperator.IS_NOT
        ),
        SmartValueKind.NUMBER
    ),
    RELEASE_DATE(
        "Release Date",
        listOf(SmartRuleOperator.NEWER_THAN, SmartRuleOperator.OLDER_THAN),
        SmartValueKind.RELATIVE_AGE
    ),
    DATE_ADDED(
        "Date Added",
        listOf(SmartRuleOperator.NEWER_THAN, SmartRuleOperator.OLDER_THAN),
        SmartValueKind.RELATIVE_AGE
    ),
    LAST_PLAYED(
        "Last Played",
        listOf(SmartRuleOperator.NEWER_THAN, SmartRuleOperator.OLDER_THAN, SmartRuleOperator.NEVER_PLAYED),
        SmartValueKind.RELATIVE_AGE
    ),
    PLAY_COUNT(
        "Play Count",
        listOf(SmartRuleOperator.GREATER_THAN, SmartRuleOperator.LESS_THAN, SmartRuleOperator.IS, SmartRuleOperator.IS_NOT),
        SmartValueKind.NUMBER
    ),
    YEAR(
        "Year",
        listOf(SmartRuleOperator.IS, SmartRuleOperator.GREATER_THAN, SmartRuleOperator.LESS_THAN, SmartRuleOperator.IS_NOT),
        SmartValueKind.NUMBER
    ),
    FAVORITE(
        "Favorite",
        listOf(SmartRuleOperator.IS),
        SmartValueKind.BOOLEAN
    ),
    AUDIO_QUALITY(
        "Audio Quality",
        listOf(SmartRuleOperator.IS, SmartRuleOperator.IS_NOT),
        SmartValueKind.QUALITY
    ),
    EXPLICIT(
        "Explicit",
        listOf(SmartRuleOperator.IS),
        SmartValueKind.BOOLEAN
    ),
    DOWNLOADED(
        "Downloaded",
        listOf(SmartRuleOperator.IS),
        SmartValueKind.BOOLEAN
    )
}

enum class SmartRuleOperator(val label: String) {
    IS("is"),
    IS_NOT("is not"),
    CONTAINS("contains"),
    DOES_NOT_CONTAIN("does not contain"),
    GREATER_THAN("is after / greater than"),
    LESS_THAN("is before / less than"),
    NEWER_THAN("newer than"),
    OLDER_THAN("older than"),
    NEVER_PLAYED("never played"),
    HAS_ANY("has any rank")
}

enum class SmartValueKind {
    TEXT, NUMBER, BOOLEAN, QUALITY, RELATIVE_AGE
}

sealed class SmartRuleNode {
    abstract val id: String

    data class Rule(
        override val id: String = UUID.randomUUID().toString(),
        val field: SmartRuleField = SmartRuleField.ARTIST,
        val operator: SmartRuleOperator = SmartRuleOperator.CONTAINS,
        val value: String = ""
    ) : SmartRuleNode()

    data class Group(
        override val id: String = UUID.randomUUID().toString(),
        val matchMode: SmartMatchMode = SmartMatchMode.ANY,
        val children: List<SmartRuleNode> = listOf(Rule())
    ) : SmartRuleNode()
}

data class SmartPlaylistConfig(
    val matchMode: SmartMatchMode = SmartMatchMode.ALL,
    val nodes: List<SmartRuleNode> = listOf(SmartRuleNode.Rule()),
    val limitCount: Int? = 50,
    val sortBy: SmartSortBy = SmartSortBy.RANDOM
)

object SmartPlaylistSerializer {
    private const val MARKER_START_LUNAR = "<!--LUNAR_SMART:"
    private const val MARKER_START_CREED = "<!--CREED_SMART:"
    private const val MARKER_END = "-->"

    fun stripMetadata(rawOverview: String?): String {
        if (rawOverview.isNullOrBlank()) return ""
        val idxLunar = rawOverview.indexOf(MARKER_START_LUNAR)
        val idxCreed = rawOverview.indexOf(MARKER_START_CREED)
        val idx = when {
            idxLunar >= 0 && idxCreed >= 0 -> minOf(idxLunar, idxCreed)
            idxLunar >= 0 -> idxLunar
            else -> idxCreed
        }
        return if (idx >= 0) rawOverview.substring(0, idx).trim() else rawOverview.trim()
    }

    fun attachMetadata(userDescription: String, config: SmartPlaylistConfig?): String {
        val cleanDesc = stripMetadata(userDescription)
        if (config == null) return cleanDesc
        val encoded = encodeConfig(config).toString()
        return if (cleanDesc.isEmpty()) {
            "$MARKER_START_LUNAR$encoded$MARKER_END"
        } else {
            "$cleanDesc\n\n$MARKER_START_LUNAR$encoded$MARKER_END"
        }
    }

    fun extractConfig(rawOverview: String?): SmartPlaylistConfig? {
        if (rawOverview.isNullOrBlank()) return null
        var start = rawOverview.indexOf(MARKER_START_LUNAR)
        var markerLen = MARKER_START_LUNAR.length
        if (start < 0) {
            start = rawOverview.indexOf(MARKER_START_CREED)
            markerLen = MARKER_START_CREED.length
        }
        if (start < 0) return null
        val jsonStart = start + markerLen
        val end = rawOverview.indexOf(MARKER_END, jsonStart)
        if (end < 0) return null
        val jsonStr = rawOverview.substring(jsonStart, end)
        return runCatching { decodeConfig(JSONObject(jsonStr)) }.getOrNull()
    }

    private fun encodeConfig(config: SmartPlaylistConfig): JSONObject = JSONObject().apply {
        put("matchMode", config.matchMode.name)
        put("limitCount", config.limitCount ?: -1)
        put("sortBy", config.sortBy.name)
        put("nodes", JSONArray().apply {
            config.nodes.forEach { put(encodeNode(it)) }
        })
    }

    private fun encodeNode(node: SmartRuleNode): JSONObject = JSONObject().apply {
        when (node) {
            is SmartRuleNode.Rule -> {
                put("type", "rule")
                put("id", node.id)
                put("field", node.field.name)
                put("operator", node.operator.name)
                put("value", node.value)
            }
            is SmartRuleNode.Group -> {
                put("type", "group")
                put("id", node.id)
                put("matchMode", node.matchMode.name)
                put("children", JSONArray().apply {
                    node.children.forEach { put(encodeNode(it)) }
                })
            }
        }
    }

    private fun decodeConfig(obj: JSONObject): SmartPlaylistConfig {
        val matchMode = runCatching { SmartMatchMode.valueOf(obj.optString("matchMode", "ALL")) }
            .getOrDefault(SmartMatchMode.ALL)
        val rawLimit = obj.optInt("limitCount", 50)
        val limitCount = if (rawLimit <= 0) null else rawLimit
        val sortBy = runCatching { SmartSortBy.valueOf(obj.optString("sortBy", "RANDOM")) }
            .getOrDefault(SmartSortBy.RANDOM)
        val arr = obj.optJSONArray("nodes") ?: JSONArray()
        val nodes = (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { decodeNode(it) }
        }
        return SmartPlaylistConfig(
            matchMode = matchMode,
            nodes = nodes.ifEmpty { listOf(SmartRuleNode.Rule()) },
            limitCount = limitCount,
            sortBy = sortBy
        )
    }

    private fun decodeNode(obj: JSONObject): SmartRuleNode? {
        return when (obj.optString("type")) {
            "group" -> {
                val mode = runCatching { SmartMatchMode.valueOf(obj.optString("matchMode", "ANY")) }
                    .getOrDefault(SmartMatchMode.ANY)
                val arr = obj.optJSONArray("children") ?: JSONArray()
                val children = (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { decodeNode(it) }
                }
                SmartRuleNode.Group(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    matchMode = mode,
                    children = children
                )
            }
            else -> {
                val field = runCatching { SmartRuleField.valueOf(obj.optString("field", "ARTIST")) }
                    .getOrDefault(SmartRuleField.ARTIST)
                val op = runCatching { SmartRuleOperator.valueOf(obj.optString("operator", "CONTAINS")) }
                    .getOrDefault(field.operators.first())
                SmartRuleNode.Rule(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    field = field,
                    operator = op,
                    value = obj.optString("value", "")
                )
            }
        }
    }
}

object SmartPlaylistEvaluator {
    data class TrackRemoteMeta(
        @SerializedName("y") val year: Int?,
        @SerializedName("pd") val premiereDateEpoch: Long = 0L,
        @SerializedName("g") val genresText: String,
        @SerializedName("f") val isFavorite: Boolean,
        @SerializedName("tg") val tags: List<String> = emptyList(),
        @SerializedName("pc") val playCount: Int = 0,
        @SerializedName("lp") val lastPlayedEpoch: Long = 0L,
        @SerializedName("dc") val dateCreatedEpoch: Long = 0L,
        @SerializedName("dur") val durationTicks: Long = 0L
    )

    private data class MetaSnapshot(
        @SerializedName("v") val syncVersion: Int,
        @SerializedName("t") val savedAt: Long,
        @SerializedName("m") val tracks: Map<String, TrackRemoteMeta>
    )

    private const val META_KEY = "smart_track_meta"
    private const val META_MAX_AGE_MS = 30 * 60 * 1000L

    // Outlives the sheet, so typing in a rule doesn't cancel and restart the download
    private val fetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchLock = Mutex()
    private var pendingFetch: Deferred<Map<String, TrackRemoteMeta>>? = null

    @Volatile
    private var snapshot: MetaSnapshot? = null

    fun clearCache() {
        snapshot = null
        LocalSnapshotCache.invalidate(META_KEY)
    }

    suspend fun prefetch() {
        getTrackMetaMap()
    }

    suspend fun recordTrackFavorite(trackId: UUID, isFavorite: Boolean) {
        fetchLock.withLock {
            val currentSnap = snapshot
                ?: LocalSnapshotCache.read<MetaSnapshot>(META_KEY, MetaSnapshot::class.java)
                ?: return@withLock
            val key = trackId.toString().lowercase()
            val existing = currentSnap.tracks[key] ?: return@withLock
            val updatedTracks = currentSnap.tracks.toMutableMap().apply {
                put(key, existing.copy(isFavorite = isFavorite))
            }
            val updatedSnap = currentSnap.copy(tracks = updatedTracks)
            snapshot = updatedSnap
            LocalSnapshotCache.write(META_KEY, updatedSnap)
        }
    }

    suspend fun recordTrackPlayed(trackId: UUID, playedAtEpochMs: Long = System.currentTimeMillis()) {
        fetchLock.withLock {
            val currentSnap = snapshot
                ?: LocalSnapshotCache.read<MetaSnapshot>(META_KEY, MetaSnapshot::class.java)
                ?: return@withLock
            val key = trackId.toString().lowercase()
            val existing = currentSnap.tracks[key] ?: return@withLock
            val updatedMeta = existing.copy(
                playCount = existing.playCount + 1,
                lastPlayedEpoch = maxOf(existing.lastPlayedEpoch, playedAtEpochMs)
            )
            val updatedTracks = currentSnap.tracks.toMutableMap().apply {
                put(key, updatedMeta)
            }
            val updatedSnap = currentSnap.copy(tracks = updatedTracks)
            snapshot = updatedSnap
            LocalSnapshotCache.write(META_KEY, updatedSnap)
        }
        LibrarySyncManager.notifyPlaylistsChanged()
    }

    private fun triggerBackgroundMetaRefresh(version: Int) {
        if (pendingFetch?.isActive == true) return
        pendingFetch = fetchScope.async {
            val fetched = JellyfinManager.fetchAllTrackSmartMetadata()
            if (fetched.isNotEmpty()) {
                val fresh = MetaSnapshot(version, System.currentTimeMillis(), fetched)
                snapshot = fresh
                LocalSnapshotCache.write(META_KEY, fresh)
            }
            fetched
        }
    }

    private suspend fun getTrackMetaMap(): Map<String, TrackRemoteMeta> {
        val version = LibrarySyncManager.syncVersion
        val fetch = fetchLock.withLock {
            val saved = snapshot
                ?: LocalSnapshotCache.read<MetaSnapshot>(META_KEY, MetaSnapshot::class.java)
            if (saved != null && saved.tracks.isNotEmpty()) {
                snapshot = saved
                val isStale = saved.syncVersion != version ||
                        (System.currentTimeMillis() - saved.savedAt >= META_MAX_AGE_MS)
                if (isStale) {
                    triggerBackgroundMetaRefresh(version)
                }
                return saved.tracks
            }
            pendingFetch?.takeIf { it.isActive } ?: fetchScope.async {
                val fetched = JellyfinManager.fetchAllTrackSmartMetadata()
                if (fetched.isNotEmpty()) {
                    val fresh = MetaSnapshot(version, System.currentTimeMillis(), fetched)
                    snapshot = fresh
                    LocalSnapshotCache.write(META_KEY, fresh)
                }
                fetched
            }.also { pendingFetch = it }
        }
        return fetch.await()
    }

    private fun extractTopTrackRank(tags: List<String>): Int? {
        for (tag in tags) {
            val trimmed = tag.trim()
            if (trimmed.startsWith("TopTracks:", ignoreCase = true) ||
                trimmed.startsWith("TopTracks=", ignoreCase = true)
            ) {
                val num = trimmed.substringAfter(':').substringAfter('=').trim().toIntOrNull()
                if (num != null && num > 0) return num
            }
        }
        return null
    }

    private fun needsRemoteMeta(nodes: List<SmartRuleNode>, sortBy: SmartSortBy): Boolean {
        val sortNeedsRemote = sortBy in setOf(
            SmartSortBy.TOP_TRACKS,
            SmartSortBy.MOST_PLAYED,
            SmartSortBy.LEAST_PLAYED,
            SmartSortBy.RECENTLY_PLAYED,
            SmartSortBy.RECENTLY_ADDED,
            SmartSortBy.OLDEST_ADDED,
            SmartSortBy.FAVORITE_DATE,
            SmartSortBy.DURATION
        )
        if (sortNeedsRemote) return true
        return nodes.any { node ->
            when (node) {
                is SmartRuleNode.Group -> needsRemoteMeta(node.children, SmartSortBy.RANDOM)
                is SmartRuleNode.Rule -> node.field in setOf(
                    SmartRuleField.RELEASE_DATE,
                    SmartRuleField.DATE_ADDED,
                    SmartRuleField.LAST_PLAYED,
                    SmartRuleField.PLAY_COUNT,
                    SmartRuleField.YEAR,
                    SmartRuleField.GENRE,
                    SmartRuleField.FAVORITE,
                    SmartRuleField.TAG,
                    SmartRuleField.POPULAR,
                    SmartRuleField.MOOD,
                    SmartRuleField.TOP_TRACKS
                )
            }
        }
    }

    suspend fun getCachedGenres(): List<String> {
        val saved = snapshot
            ?: LocalSnapshotCache.read<MetaSnapshot>(META_KEY, MetaSnapshot::class.java)?.also { snapshot = it }
        val map = saved?.tracks ?: return emptyList()
        return map.values
            .flatMap { it.genresText.split(",") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    suspend fun getAllAvailableTags(): List<String> {
        val map = runCatching { getTrackMetaMap() }.getOrDefault(emptyMap())
        return map.values
            .flatMap { it.tags }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    suspend fun getAllAvailableMoods(): List<String> {
        val map = runCatching { getTrackMetaMap() }.getOrDefault(emptyMap())
        return map.values
            .flatMap { it.tags }
            .mapNotNull { raw ->
                val trimmed = raw.trim()
                when {
                    trimmed.startsWith("MOOD:", ignoreCase = true) -> trimmed.substringAfter(':').trim()
                    trimmed.startsWith("MOOD=", ignoreCase = true) -> trimmed.substringAfter('=').trim()
                    else -> null
                }
            }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    data class TrackEvalContext(
        val track: TrackEntity,
        val albumYear: Int?,
        val premiereDateEpoch: Long,
        val dateCreatedEpoch: Long,
        val lastPlayedEpoch: Long,
        val playCount: Int,
        val albumGenresText: String,
        val tags: List<String>,
        val isDownloaded: Boolean,
        val isFavorite: Boolean
    )

    suspend fun evaluateLocalTracks(config: SmartPlaylistConfig): List<TrackEntity> {
        val localTracks = if (LibrarySyncManager.isReady()) {
            LibrarySyncManager.dao().getAllTracksOnce()
        } else {
            emptyList()
        }

        val allTracks = localTracks.ifEmpty {
            JellyfinManager.getAllSongs(forceNetwork = false).map { song ->
                TrackEntity(
                    id = song.id.toString(),
                    albumId = song.albumId?.toString() ?: "",
                    albumTitle = song.albumTitle,
                    discNumber = song.discNumber,
                    trackNumber = song.trackNumber,
                    title = song.title,
                    artist = song.artist,
                    imageUrl = song.imageUrl,
                    isLossless = song.isLossless,
                    losslessLabel = song.losslessLabel,
                    isExplicit = song.isExplicit,
                    isFavorite = false
                )
            }
        }
        if (allTracks.isEmpty()) return emptyList()

        val downloadedIds = DownloadManager.getDownloadedTrackIds().map { it.toString().lowercase() }.toSet()

        val activeNodes = pruneEmptyNodes(config.nodes)
        val hasRichRoomMeta = localTracks.any {
            it.year > 0 || it.dateCreatedEpoch > 0L || it.genresText.isNotEmpty() || it.tagsText.isNotEmpty() || it.playCount > 0
        }
        val remoteMetaMap = if (!hasRichRoomMeta && needsRemoteMeta(activeNodes, config.sortBy)) {
            getTrackMetaMap().also { check(it.isNotEmpty()) { "Couldn't load song details" } }
        } else {
            snapshot?.tracks.orEmpty()
        }

        fun resolveYear(t: TrackEntity): Int? =
            t.year.takeIf { it > 0 } ?: remoteMetaMap[t.id.lowercase()]?.year
        fun resolvePremiere(t: TrackEntity): Long =
            if (t.premiereDateEpoch > 0L) t.premiereDateEpoch else (remoteMetaMap[t.id.lowercase()]?.premiereDateEpoch ?: 0L)
        fun resolveCreated(t: TrackEntity): Long =
            if (t.dateCreatedEpoch > 0L) t.dateCreatedEpoch else (remoteMetaMap[t.id.lowercase()]?.dateCreatedEpoch ?: 0L)
        fun resolveLastPlayed(t: TrackEntity): Long =
            if (t.lastPlayedEpoch > 0L) t.lastPlayedEpoch else (remoteMetaMap[t.id.lowercase()]?.lastPlayedEpoch ?: 0L)
        fun resolvePlayCount(t: TrackEntity): Int =
            maxOf(t.playCount, remoteMetaMap[t.id.lowercase()]?.playCount ?: 0)
        fun resolveDuration(t: TrackEntity): Long =
            if (t.durationTicks > 0L) t.durationTicks else (remoteMetaMap[t.id.lowercase()]?.durationTicks ?: 0L)
        fun resolveGenres(t: TrackEntity): String =
            t.genresText.ifBlank { remoteMetaMap[t.id.lowercase()]?.genresText.orEmpty() }
        fun resolveTags(t: TrackEntity): List<String> =
            if (t.tagsText.isNotBlank()) t.tagsText.split("||").filter { it.isNotBlank() }
            else remoteMetaMap[t.id.lowercase()]?.tags.orEmpty()

        val matched = if (activeNodes.isEmpty()) {
            allTracks
        } else {
            allTracks.filter { track ->
                val key = track.id.lowercase()
                val remote = remoteMetaMap[key]
                val uuid = runCatching { UUID.fromString(track.id) }.getOrNull()
                val isFav = track.isFavorite ||
                        (remote?.isFavorite == true) ||
                        (uuid != null && JellyfinManager.isTrackFavorite(uuid))

                val ctx = TrackEvalContext(
                    track = track,
                    albumYear = resolveYear(track),
                    premiereDateEpoch = resolvePremiere(track),
                    dateCreatedEpoch = resolveCreated(track),
                    lastPlayedEpoch = resolveLastPlayed(track),
                    playCount = resolvePlayCount(track),
                    albumGenresText = resolveGenres(track),
                    tags = resolveTags(track),
                    isDownloaded = key in downloadedIds,
                    isFavorite = isFav
                )
                evaluateGroup(config.matchMode, activeNodes, ctx)
            }
        }

        val sorted = when (config.sortBy) {
            SmartSortBy.RANDOM -> matched.shuffled()
            SmartSortBy.TOP_TRACKS -> matched.sortedWith(
                compareBy(
                    { extractTopTrackRank(resolveTags(it)) ?: Int.MAX_VALUE },
                    { it.title.lowercase() }
                )
            )
            SmartSortBy.RECENTLY_ADDED -> matched.sortedByDescending { resolveCreated(it) }
            SmartSortBy.OLDEST_ADDED -> matched.sortedBy {
                resolveCreated(it).let { ts -> if (ts > 0L) ts else Long.MAX_VALUE }
            }
            SmartSortBy.MOST_PLAYED -> matched.sortedByDescending { resolvePlayCount(it) }
            SmartSortBy.LEAST_PLAYED -> matched.sortedBy { resolvePlayCount(it) }
            SmartSortBy.RECENTLY_PLAYED -> matched.sortedByDescending { resolveLastPlayed(it) }
            SmartSortBy.FAVORITE_DATE -> matched.sortedWith(
                compareByDescending<TrackEntity> {
                    val key = it.id.lowercase()
                    val uuid = runCatching { UUID.fromString(it.id) }.getOrNull()
                    it.isFavorite || (remoteMetaMap[key]?.isFavorite == true) || (uuid != null && JellyfinManager.isTrackFavorite(uuid))
                }.thenByDescending {
                    val uuid = runCatching { UUID.fromString(it.id) }.getOrNull()
                    val favTs = if (uuid != null) JellyfinManager.getFavoriteTimestamp(uuid) else 0L
                    if (favTs > 0L) favTs else resolveCreated(it)
                }
            )
            SmartSortBy.DURATION -> matched.sortedByDescending { resolveDuration(it) }
            SmartSortBy.TRACK_NUMBER -> matched.sortedWith(
                compareBy({ it.discNumber }, { it.trackNumber }, { it.title.lowercase() })
            )
            SmartSortBy.TITLE_AZ -> matched.sortedBy { it.title.lowercase() }
            SmartSortBy.ARTIST_AZ -> matched.sortedBy { it.artist.lowercase() }
        }

        return if (config.limitCount != null && config.limitCount > 0) {
            sorted.take(config.limitCount)
        } else {
            sorted
        }
    }

    private fun pruneEmptyNodes(nodes: List<SmartRuleNode>): List<SmartRuleNode> {
        return nodes.mapNotNull { node ->
            when (node) {
                is SmartRuleNode.Rule -> {
                    if (node.field.valueKind == SmartValueKind.TEXT && node.value.isBlank()) null else node
                }
                is SmartRuleNode.Group -> {
                    val validChildren = pruneEmptyNodes(node.children)
                    if (validChildren.isEmpty()) null else node.copy(children = validChildren)
                }
            }
        }
    }
    private fun evaluateGroup(
        mode: SmartMatchMode,
        nodes: List<SmartRuleNode>,
        ctx: TrackEvalContext
    ): Boolean {
        if (nodes.isEmpty()) return true
        return when (mode) {
            SmartMatchMode.ALL -> nodes.all { evaluateNode(it, ctx) }
            SmartMatchMode.ANY -> nodes.any { evaluateNode(it, ctx) }
        }
    }
    private fun evaluateNode(node: SmartRuleNode, ctx: TrackEvalContext): Boolean {
        return when (node) {
            is SmartRuleNode.Group -> evaluateGroup(node.matchMode, node.children, ctx)
            is SmartRuleNode.Rule -> evaluateRule(node, ctx)
        }
    }
    private fun evaluateRule(rule: SmartRuleNode.Rule, ctx: TrackEvalContext): Boolean {
        val t = ctx.track
        return when (rule.field) {
            SmartRuleField.ARTIST -> matchString(t.artist, rule.operator, rule.value)
            SmartRuleField.ALBUM -> matchString(t.albumTitle, rule.operator, rule.value)
            SmartRuleField.TITLE -> matchString(t.title, rule.operator, rule.value)
            SmartRuleField.TAG -> {
                val q = rule.value.trim()
                if (q.isEmpty()) true
                else when (rule.operator) {
                    SmartRuleOperator.IS -> ctx.tags.any { it.equals(q, ignoreCase = true) }
                    SmartRuleOperator.IS_NOT -> ctx.tags.none { it.equals(q, ignoreCase = true) }
                    SmartRuleOperator.CONTAINS -> ctx.tags.any { it.contains(q, ignoreCase = true) }
                    SmartRuleOperator.DOES_NOT_CONTAIN -> ctx.tags.none { it.contains(q, ignoreCase = true) }
                    else -> ctx.tags.any { it.contains(q, ignoreCase = true) }
                }
            }
            SmartRuleField.POPULAR -> {
                val wantPopular = !rule.value.equals("false", ignoreCase = true)
                val hasPopular = ctx.tags.any { it.equals("Popular", ignoreCase = true) }
                hasPopular == wantPopular
            }
            SmartRuleField.MOOD -> {
                val q = rule.value.trim().removePrefix("MOOD:").removePrefix("mood:").trim()
                if (q.isEmpty()) true
                else {
                    val trackMoods = ctx.tags.mapNotNull { raw ->
                        val t = raw.trim()
                        when {
                            t.startsWith("MOOD:", ignoreCase = true) -> t.substringAfter(':').trim()
                            t.startsWith("MOOD=", ignoreCase = true) -> t.substringAfter('=').trim()
                            else -> t
                        }
                    }
                    when (rule.operator) {
                        SmartRuleOperator.IS -> trackMoods.any { it.equals(q, ignoreCase = true) }
                        SmartRuleOperator.IS_NOT -> trackMoods.none { it.equals(q, ignoreCase = true) }
                        SmartRuleOperator.CONTAINS -> trackMoods.any { it.contains(q, ignoreCase = true) }
                        SmartRuleOperator.DOES_NOT_CONTAIN -> trackMoods.none { it.contains(q, ignoreCase = true) }
                        else -> trackMoods.any { it.contains(q, ignoreCase = true) }
                    }
                }
            }
            SmartRuleField.TOP_TRACKS -> {
                val rank = extractTopTrackRank(ctx.tags)
                if (rule.operator == SmartRuleOperator.HAS_ANY) {
                    rank != null
                } else {
                    val targetRank = rule.value.trim().toIntOrNull() ?: return (rank != null)
                    if (rank == null) return false
                    when (rule.operator) {
                        SmartRuleOperator.IS -> rank == targetRank
                        SmartRuleOperator.IS_NOT -> rank != targetRank
                        SmartRuleOperator.GREATER_THAN -> rank > targetRank
                        SmartRuleOperator.LESS_THAN -> rank < targetRank
                        else -> rank == targetRank
                    }
                }
            }
            SmartRuleField.GENRE -> matchString(ctx.albumGenresText, rule.operator, rule.value)
            SmartRuleField.RELEASE_DATE -> {
                val cutoffEpoch = parseRelativeCutoffEpoch(rule.value) ?: return true
                val trackReleaseEpoch = when {
                    ctx.premiereDateEpoch > 0L -> ctx.premiereDateEpoch
                    ctx.albumYear != null && ctx.albumYear > 0 -> {
                        java.time.LocalDate.of(ctx.albumYear, 1, 1)
                            .atStartOfDay(java.time.ZoneOffset.UTC)
                            .toInstant()
                            .toEpochMilli()
                    }
                    else -> return false
                }
                when (rule.operator) {
                    SmartRuleOperator.NEWER_THAN -> trackReleaseEpoch >= cutoffEpoch
                    SmartRuleOperator.OLDER_THAN -> trackReleaseEpoch < cutoffEpoch
                    else -> trackReleaseEpoch >= cutoffEpoch
                }
            }
            SmartRuleField.DATE_ADDED -> {
                val cutoffEpoch = parseRelativeCutoffEpoch(rule.value) ?: return true
                if (ctx.dateCreatedEpoch <= 0L) return false
                when (rule.operator) {
                    SmartRuleOperator.NEWER_THAN -> ctx.dateCreatedEpoch >= cutoffEpoch
                    SmartRuleOperator.OLDER_THAN -> ctx.dateCreatedEpoch < cutoffEpoch
                    else -> ctx.dateCreatedEpoch >= cutoffEpoch
                }
            }
            SmartRuleField.LAST_PLAYED -> {
                if (rule.operator == SmartRuleOperator.NEVER_PLAYED) {
                    return ctx.lastPlayedEpoch <= 0L && ctx.playCount <= 0
                }
                val cutoffEpoch = parseRelativeCutoffEpoch(rule.value) ?: return true
                if (ctx.lastPlayedEpoch <= 0L) return false
                when (rule.operator) {
                    SmartRuleOperator.NEWER_THAN -> ctx.lastPlayedEpoch >= cutoffEpoch
                    SmartRuleOperator.OLDER_THAN -> ctx.lastPlayedEpoch < cutoffEpoch
                    else -> ctx.lastPlayedEpoch >= cutoffEpoch
                }
            }
            SmartRuleField.PLAY_COUNT -> {
                val targetCount = rule.value.trim().toIntOrNull() ?: return true
                when (rule.operator) {
                    SmartRuleOperator.IS -> ctx.playCount == targetCount
                    SmartRuleOperator.IS_NOT -> ctx.playCount != targetCount
                    SmartRuleOperator.GREATER_THAN -> ctx.playCount > targetCount
                    SmartRuleOperator.LESS_THAN -> ctx.playCount < targetCount
                    else -> ctx.playCount >= targetCount
                }
            }
            SmartRuleField.YEAR -> {
                val targetYear = rule.value.trim().toIntOrNull() ?: return true
                val yearMatch = ctx.albumYear ?: return false
                when (rule.operator) {
                    SmartRuleOperator.IS -> yearMatch == targetYear
                    SmartRuleOperator.IS_NOT -> yearMatch != targetYear
                    SmartRuleOperator.GREATER_THAN -> yearMatch > targetYear
                    SmartRuleOperator.LESS_THAN -> yearMatch < targetYear
                    else -> yearMatch == targetYear
                }
            }
            SmartRuleField.FAVORITE -> {
                val wantTrue = !rule.value.equals("false", ignoreCase = true)
                ctx.isFavorite == wantTrue
            }
            SmartRuleField.EXPLICIT -> {
                val wantTrue = !rule.value.equals("false", ignoreCase = true)
                t.isExplicit == wantTrue
            }
            SmartRuleField.DOWNLOADED -> {
                val wantTrue = !rule.value.equals("false", ignoreCase = true)
                ctx.isDownloaded == wantTrue
            }
            SmartRuleField.AUDIO_QUALITY -> {
                val target = rule.value.ifBlank { "Lossless" }
                val actual = when {
                    t.losslessLabel?.startsWith("Hi-Res", ignoreCase = true) == true -> "Hi-Res Lossless"
                    t.isLossless || t.losslessLabel?.contains("Lossless", ignoreCase = true) == true -> "Lossless"
                    else -> "Lossy"
                }
                val isMatch = when {
                    target.equals("Lossless", ignoreCase = true) ->
                        actual == "Lossless" || actual == "Hi-Res Lossless"
                    target.equals("Lossy", ignoreCase = true) ||
                            target.equals("High Quality", ignoreCase = true) ||
                            target.equals("High Efficiency", ignoreCase = true) ->
                        actual == "Lossy"
                    else -> actual.equals(target, ignoreCase = true)
                }
                if (rule.operator == SmartRuleOperator.IS_NOT) !isMatch else isMatch
            }
        }
    }
    private fun parseRelativeCutoffEpoch(rawValue: String): Long? {
        val clean = rawValue.trim()
        if (clean.isEmpty()) return null
        val parts = clean.split(":", " ").map { it.trim() }.filter { it.isNotEmpty() }
        val amount = parts.getOrNull(0)?.toLongOrNull() ?: return null
        if (amount <= 0L) return null
        val unit = parts.getOrNull(1)?.lowercase() ?: "days"
        val now = java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC)
        val cutoff = when {
            unit.startsWith("hour") -> now.minusHours(amount)
            unit.startsWith("day") -> now.minusDays(amount)
            unit.startsWith("week") -> now.minusWeeks(amount)
            unit.startsWith("month") -> now.minusMonths(amount)
            else -> now.minusYears(amount)
        }
        return cutoff.toInstant().toEpochMilli()
    }

    private fun matchString(actual: String, op: SmartRuleOperator, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return when (op) {
            SmartRuleOperator.IS -> actual.equals(q, ignoreCase = true)
            SmartRuleOperator.IS_NOT -> !actual.equals(q, ignoreCase = true)
            SmartRuleOperator.CONTAINS -> actual.contains(q, ignoreCase = true)
            SmartRuleOperator.DOES_NOT_CONTAIN -> !actual.contains(q, ignoreCase = true)
            else -> actual.contains(q, ignoreCase = true)
        }
    }
}
