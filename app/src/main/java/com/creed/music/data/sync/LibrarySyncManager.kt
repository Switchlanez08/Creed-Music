package com.creed.music

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.util.UUID


object LibrarySyncManager {
    private const val PREFS_NAME = "creed_library_sync_prefs"
    private const val KEY_LAST_FULL_SYNC_MS = "last_full_sync_ms"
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

    private fun markFullSyncCompleted() {
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putLong(KEY_LAST_FULL_SYNC_MS, System.currentTimeMillis())
            ?.apply()
    }

    /**
     * Symfonium-style startup sync:
     * - Runs a full library sync at most once every 24 hours (unless forced or DB is empty).
     * - Otherwise performs a fast incremental sync of recently added albums + Home rows.
     */
    suspend fun syncSmartStartup() = withContext(Dispatchers.IO) {
        val currentDao = db?.musicDao() ?: return@withContext
        val hasLocalData = currentDao.getAllAlbumsOnce().isNotEmpty()
        val elapsedMs = System.currentTimeMillis() - getLastFullSyncMs()

        if (!hasLocalData || elapsedMs >= FULL_SYNC_INTERVAL_MS) {
            syncFullLibrary()
        } else {
            syncRecentDelta()
        }
    }

    /** Fast lightweight sync: only updates the newest 50 albums and Home feed snapshots. */
    suspend fun syncRecentDelta() = withContext(Dispatchers.IO) {
        if (isSyncing) return@withContext
        val currentDao = db?.musicDao() ?: return@withContext
        isSyncing = true

        try {
            if (!JellyfinManager.isCurrentServerReachable()) return@withContext
            val recentTracksDeferred = async { JellyfinManager.getAllSongs(limit = 50, recentlyAdded = true, forceNetwork = true) }
            val recentAlbumsDeferred = async { JellyfinManager.getAlbums(recentlyAdded = true, limit = 50, forceNetwork = true) }
            val playlistsDeferred = async { JellyfinManager.getPlaylists(forceNetwork = true) }

            val recentTracks = recentTracksDeferred.await()
            if (recentTracks.isNotEmpty()) {
                currentDao.upsertTracks(
                    recentTracks.map { song ->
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
                )
            }

            val playlists = playlistsDeferred.await()
            val remotePlaylistIds = playlists.map { it.id.toString() }.toSet()
            val stalePlaylistIds = currentDao.getAllPlaylistsOnce()
                .map { it.id }
                .filter { it !in remotePlaylistIds }
            stalePlaylistIds.chunked(500).forEach { chunk ->
                currentDao.deletePlaylistsByIds(chunk)
            }
            if (playlists.isNotEmpty()) {
                currentDao.upsertPlaylists(
                    playlists.map {
                        PlaylistEntity(id = it.id.toString(), title = it.title, songCount = it.songCount, imageUrl = it.imageUrl)
                    }
                )
            }

            val recentAlbums = recentAlbumsDeferred.await()
            if (recentAlbums.isNotEmpty()) {
                val existingById = currentDao.getAllAlbumsOnce().associateBy { it.id }
                currentDao.upsertAlbums(
                    recentAlbums.mapIndexed { idx, album ->
                        val prev = existingById[album.id.toString()]
                        AlbumEntity(
                            id = album.id.toString(),
                            title = album.title,
                            artistName = album.artist,
                            artistId = prev?.artistId,
                            genreAndYear = prev?.genreAndYear ?: "Music",
                            isLossless = prev?.isLossless ?: false,
                            losslessLabel = prev?.losslessLabel,
                            isExplicit = album.isExplicit || (prev?.isExplicit == true),
                            isFavorite = album.isFavorite,
                            description = prev?.description ?: "",
                            imageUrl = album.imageUrl,
                            releaseDateText = prev?.releaseDateText,
                            summaryText = prev?.summaryText ?: "",
                            labelText = prev?.labelText,
                            dateCreatedEpoch = 1_000_000L - idx
                        )
                    }
                )
            }

            // Refresh dynamic Home rows in parallel without touching the full 15k track table
            listOf(
                async { runCatching { JellyfinManager.getRecentlyPlayedAlbums(forceNetwork = true) } },
                async { runCatching { JellyfinManager.getNewReleasesForYou(forceNetwork = true) } },
                async { runCatching { JellyfinManager.getHomeTopPicks(forceNetwork = true) } },
                async { runCatching { JellyfinManager.getMoodPlaylists(forceNetwork = true) } }
            ).awaitAll()

            SmartPlaylistEvaluator.clearCache()
            syncVersion++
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

            // 1. Sync Artists & prune deleted/revoked ones (case-insensitive UUID match)
            val artists = JellyfinManager.getArtists(forceNetwork = true)
            val tracks = JellyfinManager.getAllSongs(forceNetwork = true)
            val albums = JellyfinManager.getAlbums(forceNetwork = true)

            // Guard: never wipe the local Room cache if network requests failed or returned empty offline
            if (artists.isEmpty() && albums.isEmpty() && tracks.isEmpty()) {
                return@withContext
            }

            val remoteArtistIds = artists.map { it.id.toString().lowercase() }.toSet()
            currentDao.getAllArtistsOnce()
                .map { it.id }
                .filter { it.lowercase() !in remoteArtistIds }
                .chunked(500)
                .forEach { currentDao.deleteArtistsByIds(it) }
            if (artists.isNotEmpty()) {
                currentDao.upsertArtists(
                    artists.map { ArtistEntity(id = it.id.toString(), name = it.name, imageUrl = it.imageUrl) }
                )
            }

            // 2. Prune deleted/revoked tracks, and upsert current catalog
            val remoteTrackIds = tracks.map { it.id.toString().lowercase() }.toSet()
            currentDao.getAllTracksOnce()
                .map { it.id }
                .filter { it.lowercase() !in remoteTrackIds }
                .chunked(500)
                .forEach { currentDao.deleteTracksByIds(it) }
            if (tracks.isNotEmpty()) {
                currentDao.upsertTracks(
                    tracks.map { song ->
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
                )
            }

            // Build lookup of albums that have at least one explicit track
            val explicitAlbumKeys = tracks
                .filter { it.isExplicit && it.albumTitle.isNotBlank() }
                .map { "${it.albumTitle.lowercase().trim()}|${it.artist.lowercase().trim()}" }
                .toSet()
            val explicitAlbumTitlesOnly = tracks
                .filter { it.isExplicit && it.albumTitle.isNotBlank() && !it.albumTitle.equals("Single", ignoreCase = true) }
                .map { it.albumTitle.lowercase().trim() }
                .toSet()

            // 3. Prune deleted/revoked albums, and preserve DateCreated order
            val recentOrderIds = JellyfinManager.getAlbums(recentlyAdded = true, limit = 50, forceNetwork = true)
                .mapIndexed { idx, album -> album.id to (1_000_000L - idx) }
                .toMap()

            val remoteAlbumIds = albums.map { it.id.toString().lowercase() }.toSet()
            currentDao.getAllAlbumsOnce()
                .map { it.id }
                .filter { it.lowercase() !in remoteAlbumIds }
                .chunked(500)
                .forEach { currentDao.deleteAlbumsByIds(it) }
            val tracksByAlbumId = tracks
                .filter { it.albumId != null }
                .groupBy { it.albumId!!.toString().lowercase() }

            if (albums.isNotEmpty()) {
                currentDao.upsertAlbums(
                    albums.mapIndexed { idx, album ->
                        val titleKey = album.title.lowercase().trim()
                        val fullKey = "$titleKey|${album.artist.lowercase().trim()}"
                        val inheritedExplicit = album.isExplicit ||
                                fullKey in explicitAlbumKeys ||
                                titleKey in explicitAlbumTitlesOnly
                        val albumTracks = tracksByAlbumId[album.id.toString().lowercase()].orEmpty()
                        val bestQualityLabel = albumTracks.firstOrNull { it.losslessLabel?.startsWith("Hi-Res") == true }?.losslessLabel
                            ?: albumTracks.firstOrNull { it.isLossless }?.losslessLabel
                            ?: albumTracks.firstOrNull { it.losslessLabel != null }?.losslessLabel

                        AlbumEntity(
                            id = album.id.toString(),
                            title = album.title,
                            artistName = album.artist,
                            artistId = null,
                            genreAndYear = "Music",
                            isLossless = albumTracks.any { it.isLossless },
                            losslessLabel = bestQualityLabel,
                            isExplicit = inheritedExplicit,
                            isFavorite = album.isFavorite,
                            description = "",
                            imageUrl = album.imageUrl,
                            releaseDateText = null,
                            summaryText = "",
                            labelText = null,
                            dateCreatedEpoch = recentOrderIds[album.id] ?: (100_000L - idx)
                        )
                    }
                )
            }

            // 4. Sync Playlists & prune deleted ones
            val playlists = JellyfinManager.getPlaylists(forceNetwork = true)
            val remotePlaylistIds = playlists.map { it.id.toString().lowercase() }.toSet()
            currentDao.getAllPlaylistsOnce()
                .map { it.id }
                .filter { it.lowercase() !in remotePlaylistIds }
                .chunked(500)
                .forEach { currentDao.deletePlaylistsByIds(it) }

            if (playlists.isNotEmpty()) {
                currentDao.upsertPlaylists(
                    playlists.map {
                        PlaylistEntity(id = it.id.toString(), title = it.title, songCount = it.songCount, imageUrl = it.imageUrl)
                    }
                )
            }

            SmartPlaylistEvaluator.clearCache()
            markFullSyncCompleted()
            syncVersion++

            // Refresh any Smart Playlists in background so server & options-sheet actions stay up to date
            playlists.forEach { pl ->
                runCatching { JellyfinManager.refreshSmartPlaylistTracksIfNeeded(pl.id) }
            }

            // Silently pre-warm artist extras in background so artist pages open instantaneously
            val allAlbumsByArtist = currentDao.getAllAlbumsOnce().groupBy { it.artistName.lowercase().trim() }
            artists.take(50).forEach { artist ->
                val primaryIds = allAlbumsByArtist[artist.name.lowercase().trim()]
                    ?.mapNotNull { runCatching { UUID.fromString(it.id) }.getOrNull() }
                    ?.toSet()
                    ?: emptySet()
                runCatching {
                    JellyfinManager.getArtistExtras(
                        resolvedId = artist.id,
                        resolvedName = artist.name,
                        primaryAlbumIds = primaryIds,
                        genres = emptyList(),
                        forceNetwork = false
                    )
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
