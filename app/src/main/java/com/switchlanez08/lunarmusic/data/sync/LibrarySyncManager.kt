package com.switchlanez08.lunarmusic

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.util.UUID


object LibrarySyncManager {
    private const val PREFS_NAME = "lunar_library_sync_prefs"
    private const val KEY_LAST_FULL_SYNC_MS = "last_full_sync_ms"
    private const val KEY_LAST_DELTA_SYNC_ISO = "last_delta_sync_iso"
    private const val FULL_SYNC_INTERVAL_MS = 24L * 60L * 60L * 1000L // 24 hours

    private var db: MusicDatabase? = null
    private var appContext: Context? = null
    @Volatile
    private var isSyncing = false

    var syncVersion by androidx.compose.runtime.mutableIntStateOf(0)
        private set

    fun notifyPlaylistsChanged() {
        syncVersion++
    }

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        LocalSnapshotCache.init(context)
        if (db == null) {
            db = MusicDatabase.getInstance(context)
        }
    }

    fun isReady(): Boolean = db != null

    fun dao(): MusicDao = requireNotNull(db) { "Call LibrarySyncManager.init(context) first" }.musicDao()

    private fun getLastFullSyncMs(): Long =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getLong(KEY_LAST_FULL_SYNC_MS, 0L) ?: 0L

    private fun getLastDeltaSyncIso(): String? =
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(KEY_LAST_DELTA_SYNC_ISO, null)

    private fun markDeltaSyncCompleted(utcIso: String = java.time.Instant.now().toString()) {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_LAST_DELTA_SYNC_ISO, utcIso)
            ?.apply()
    }

    private fun markFullSyncCompleted() {
        val nowMs = System.currentTimeMillis()
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putLong(KEY_LAST_FULL_SYNC_MS, nowMs)
            ?.putString(KEY_LAST_DELTA_SYNC_ISO, java.time.Instant.ofEpochMilli(nowMs).toString())
            ?.apply()
    }

    /**
     * Symfonium-style startup sync:
     * - Runs a full library sync at most once every 24 hours (unless forced or DB is empty).
     * - Otherwise performs an incremental delta sync fetching only items added/modified since last sync.
     */
    suspend fun syncSmartStartup() = withContext(Dispatchers.IO) {
        val currentDao = db?.musicDao() ?: return@withContext
        val hasLocalData = currentDao.getAllAlbumsOnce().isNotEmpty()
        if (!hasLocalData) {
            syncFullLibrary()
            return@withContext
        }
        if (!AppSettingsManager.syncOnEveryStartup) {
            return@withContext
        }
        val elapsedMs = System.currentTimeMillis() - getLastFullSyncMs()
        if (elapsedMs >= FULL_SYNC_INTERVAL_MS) {
            syncFullLibrary()
        } else {
            syncRecentDelta()
        }
    }

    /** Incremental mini-sync: fetches only items added or modified since the last sync timestamp. */
    suspend fun syncRecentDelta() = withContext(Dispatchers.IO) {
        if (isSyncing) return@withContext
        val currentDao = db?.musicDao() ?: return@withContext
        isSyncing = true

        try {
            if (!JellyfinManager.isCurrentServerReachable()) return@withContext
            val syncStartedIso = java.time.Instant.now().toString()
            val deltaBundle = JellyfinManager.fetchDeltaSyncBundle(getLastDeltaSyncIso()) ?: return@withContext
            val (newArtists, newAlbums, newTracks, playlists, playlistLinks) = deltaBundle

            val hasLibraryChanges = newArtists.isNotEmpty() || newAlbums.isNotEmpty() || newTracks.isNotEmpty()

            db?.withTransaction {
                if (newArtists.isNotEmpty()) currentDao.upsertArtists(newArtists)
                if (newTracks.isNotEmpty()) currentDao.upsertTracks(newTracks)
                if (newAlbums.isNotEmpty()) currentDao.upsertAlbums(newAlbums)

                val remotePlaylistIds = playlists.map { it.id.lowercase() }.toSet()
                currentDao.getAllPlaylistsOnce()
                    .map { it.id }
                    .filter { it.lowercase() !in remotePlaylistIds }
                    .chunked(500)
                    .forEach { currentDao.deletePlaylistsByIds(it) }
                if (playlists.isNotEmpty()) currentDao.upsertPlaylists(playlists)

                if (playlistLinks.isNotEmpty()) {
                    currentDao.clearAllPlaylistTracks()
                    currentDao.upsertPlaylistTracks(playlistLinks)
                }
            }

            markDeltaSyncCompleted(syncStartedIso)

            if (hasLibraryChanges) {
                newAlbums.forEach { LocalSnapshotCache.invalidate("album_detail_${it.id}") }
                newArtists.forEach { LocalSnapshotCache.invalidate("artist_detail_v4_${it.id}") }
                val now = java.time.LocalDate.now()
                val prevMonth = now.minusMonths(1)
                listOf(
                    async { runCatching { JellyfinManager.getRecentlyPlayedAlbums(forceNetwork = true) } },
                    async { runCatching { JellyfinManager.getNewReleasesForYou(forceNetwork = true) } },
                    async { runCatching { JellyfinManager.getHomeTopPicks(forceNetwork = true) } },
                    async { runCatching { JellyfinManager.getMoodPlaylists(forceNetwork = true) } },
                    async { runCatching { JellyfinManager.getWrappedStats("year", now.year, now.monthValue, forceNetwork = true) } },
                    async { runCatching { JellyfinManager.getWrappedStats("month", now.year, now.monthValue, forceNetwork = true) } },
                    async { runCatching { JellyfinManager.getWrappedStats("month", prevMonth.year, prevMonth.monthValue, forceNetwork = true) } },
                    async { runCatching { JellyfinManager.getWrappedStats("all_time", now.year, now.monthValue, forceNetwork = true) } }
                ).awaitAll()

                SmartPlaylistEvaluator.clearCache()
                syncVersion++

                playlists.forEach { pl ->
                    runCatching { UUID.fromString(pl.id) }.getOrNull()?.let { pid ->
                        runCatching { JellyfinManager.refreshSmartPlaylistTracksIfNeeded(pid) }
                    }
                }
            }
        } catch (e: Throwable) {
            android.util.Log.e("LibrarySyncManager", "Delta sync failed", e)
        } finally {
            isSyncing = false
        }
    }

    suspend fun syncFullLibrary() = withContext(Dispatchers.IO) {
        if (isSyncing) return@withContext
        val currentDao = db?.musicDao() ?: return@withContext
        isSyncing = true

        try {
            if (!JellyfinManager.isCurrentServerReachable()) return@withContext

            // 1. Symfonium-style single-pass consolidated sync: fetch full rich entities in parallel
            val fullSyncBundle = JellyfinManager.fetchFullSyncBundle()
            if (fullSyncBundle == null) {
                return@withContext
            }

            val (artistEntities, albumEntities, trackEntities, playlistEntities, playlistTrackLinks) = fullSyncBundle

            // Guard: never wipe the local Room cache if network requests failed or returned empty offline
            if (artistEntities.isEmpty() && albumEntities.isEmpty() && trackEntities.isEmpty()) {
                return@withContext
            }

            db?.withTransaction {
                val remoteArtistIds = artistEntities.map { it.id.lowercase() }.toSet()
                currentDao.getAllArtistsOnce()
                    .map { it.id }
                    .filter { it.lowercase() !in remoteArtistIds }
                    .chunked(500)
                    .forEach { currentDao.deleteArtistsByIds(it) }
                if (artistEntities.isNotEmpty()) {
                    currentDao.upsertArtists(artistEntities)
                }

                val existingTracksById = currentDao.getAllTracksOnce().associateBy { it.id.lowercase() }
                val remoteTrackIds = trackEntities.map { it.id.lowercase() }.toSet()
                existingTracksById.keys
                    .filter { it !in remoteTrackIds }
                    .chunked(500)
                    .forEach { currentDao.deleteTracksByIds(it) }
                if (trackEntities.isNotEmpty()) {
                    val mergedTracks = trackEntities.map { fresh ->
                        val prev = existingTracksById[fresh.id.lowercase()]
                        if (prev != null && !fresh.isLossless && prev.isLossless) {
                            fresh.copy(isLossless = prev.isLossless, losslessLabel = prev.losslessLabel)
                        } else {
                            fresh
                        }
                    }
                    currentDao.upsertTracks(mergedTracks)
                }

                val remoteAlbumIds = albumEntities.map { it.id.lowercase() }.toSet()
                currentDao.getAllAlbumsOnce()
                    .map { it.id }
                    .filter { it.lowercase() !in remoteAlbumIds }
                    .chunked(500)
                    .forEach { currentDao.deleteAlbumsByIds(it) }
                if (albumEntities.isNotEmpty()) {
                    currentDao.upsertAlbums(albumEntities)
                }

                val remotePlaylistIds = playlistEntities.map { it.id.lowercase() }.toSet()
                currentDao.getAllPlaylistsOnce()
                    .map { it.id }
                    .filter { it.lowercase() !in remotePlaylistIds }
                    .chunked(500)
                    .forEach { currentDao.deletePlaylistsByIds(it) }
                if (playlistEntities.isNotEmpty()) {
                    currentDao.upsertPlaylists(playlistEntities)
                }

                currentDao.clearAllPlaylistTracks()
                if (playlistTrackLinks.isNotEmpty()) {
                    currentDao.upsertPlaylistTracks(playlistTrackLinks)
                }
            }

            SmartPlaylistEvaluator.clearCache()
            markFullSyncCompleted()
            syncVersion++

            // Pre-warm Wrapped stats (Year, Current Month, Previous Month, All Time) for instant offline access
            val now = java.time.LocalDate.now()
            val prevMonth = now.minusMonths(1)
            listOf(
                async { runCatching { JellyfinManager.getWrappedStats("year", now.year, now.monthValue, forceNetwork = true) } },
                async { runCatching { JellyfinManager.getWrappedStats("month", now.year, now.monthValue, forceNetwork = true) } },
                async { runCatching { JellyfinManager.getWrappedStats("month", prevMonth.year, prevMonth.monthValue, forceNetwork = true) } },
                async { runCatching { JellyfinManager.getWrappedStats("all_time", now.year, now.monthValue, forceNetwork = true) } }
            ).awaitAll()

            // Evaluate any Smart Playlists purely from the freshly synced Room DB
            playlistEntities.forEach { pl ->
                runCatching { UUID.fromString(pl.id) }.getOrNull()?.let { pid ->
                    runCatching { JellyfinManager.refreshSmartPlaylistTracksIfNeeded(pid) }
                }
            }

            // Pre-cache artist images & animated MP4 covers into disk cache if enabled during setup
            val ctx = appContext
            if (ctx != null && AppSettingsManager.syncArtistImages) {
                val loader = coil.Coil.imageLoader(ctx)
                val artistUrls = artistEntities
                    .flatMap { listOfNotNull(it.imageUrl, it.heroImageUrl) }
                    .distinct()
                for (chunk in artistUrls.chunked(8)) {
                    chunk.map { url ->
                        async {
                            runCatching {
                                loader.execute(
                                    coil.request.ImageRequest.Builder(ctx)
                                        .data(url)
                                        .build()
                                )
                            }
                        }
                    }.awaitAll()
                }
            }

            if (ctx != null && AppSettingsManager.syncMp4Covers) {
                val motionUrls = (albumEntities.mapNotNull { it.imageUrl } +
                        artistEntities.mapNotNull { it.heroImageUrl ?: it.imageUrl })
                    .distinct()
                for (chunk in motionUrls.chunked(4)) {
                    chunk.map { url ->
                        async {
                            runCatching {
                                AnimatedCoverManager.getCachedMotionCoverFile(ctx, url)
                            }
                        }
                    }.awaitAll()
                }
            }
        } catch (e: Throwable) {
            android.util.Log.e("LibrarySyncManager", "Sync failed", e)
        } finally {
            isSyncing = false
        }
    }
    suspend fun syncAllCaches() = withContext(Dispatchers.IO) {
        if (!JellyfinManager.isCurrentServerReachable()) return@withContext

        var waitMs = 0
        while (isSyncing && waitMs < 5000) {
            kotlinx.coroutines.delay(100)
            waitMs += 100
        }

        // Wipe local Room cache & disk snapshots so revoked folders/deleted items are completely gone
        runCatching { LocalSnapshotCache.clearAll() }
        db?.musicDao()?.let { dao ->
            dao.clearAllArtists()
            dao.clearAllAlbums()
            dao.clearAllTracks()
            dao.clearAllPlaylists()
            dao.clearAllPlaylistTracks()
        }
        syncVersion++

        // 1. Refresh core Room tables (Artists, Albums, Playlists, Songs)
        syncFullLibrary()

        // 2. Refresh top-level disk snapshots in parallel (artist details load on-demand)
        listOf(
            async { runCatching { JellyfinManager.getMusicGenres(forceNetwork = true) } },
            async { runCatching { JellyfinManager.getRadioStations(forceNetwork = true) } },
            async { runCatching { JellyfinManager.getNewTabContent(forceNetwork = true) } },
            async { runCatching { JellyfinManager.getHomeTopPicks(forceNetwork = true) } },
            async { runCatching { JellyfinManager.getRecentlyPlayedAlbums(forceNetwork = true) } },
            async { runCatching { JellyfinManager.getMoodPlaylists(forceNetwork = true) } },
            async { runCatching { JellyfinManager.getNewReleasesForYou(forceNetwork = true) } }
        ).awaitAll()

        syncVersion++
    }

    suspend fun syncAlbumDetail(albumId: UUID) = withContext(Dispatchers.IO) {
        JellyfinManager.getAlbumDetails(albumId, forceNetwork = true)
    }

    suspend fun toggleAlbumFavorite(albumId: UUID, newFavorite: Boolean) {
        val currentDao = db?.musicDao() ?: return
        currentDao.updateAlbumFavorite(albumId.toString(), newFavorite)
        val synced = JellyfinManager.setFavorite(albumId, newFavorite)
        if (!synced) {
            currentDao.updateAlbumFavorite(albumId.toString(), !newFavorite)
        }
        JellyfinManager.getAlbumDetails(albumId, forceNetwork = true)
    }
}
