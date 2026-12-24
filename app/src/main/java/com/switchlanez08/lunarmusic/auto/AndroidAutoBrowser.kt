@file:Suppress("PackageDirectoryMismatch")

package com.switchlanez08.lunarmusic

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import com.google.common.collect.ImmutableList

internal object AndroidAutoBrowser {
    @OptIn(UnstableApi::class)
    suspend fun getChildren(context: Context, parentId: String): ImmutableList<MediaItem> {
        return runCatching {
            val dao = MusicDatabase.getInstance(context.applicationContext).musicDao()
            val items = when {
                parentId == AndroidAutoMediaItems.ROOT_ID || parentId.isBlank() || parentId == "root" -> listOf(
                    AndroidAutoMediaItems.browsableItem(
                        mediaId = AndroidAutoMediaItems.TAB_RECENT,
                        title = "Home",
                        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                        childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                        childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                    ),
                    AndroidAutoMediaItems.browsableItem(
                        mediaId = AndroidAutoMediaItems.TAB_ALBUMS,
                        title = "Library",
                        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                        childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                        childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                    ),
                    AndroidAutoMediaItems.browsableItem(
                        mediaId = AndroidAutoMediaItems.TAB_DOWNLOADS,
                        title = "Downloads",
                        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                        childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                        childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                    )
                )
                parentId == AndroidAutoMediaItems.TAB_RECENT -> {
                    val mixAppCtx = context.applicationContext
                    val mixShortcuts = listOf(
                        Triple(
                            AndroidAutoMediaItems.MIX_TRACK,
                            "Track Mix",
                            intArrayOf(0xFFFF2D55.toInt(), 0xFFFF6B35.toInt(), 0xFF9C1F3B.toInt())
                        ),
                        Triple(
                            AndroidAutoMediaItems.MIX_ALBUM,
                            "Album Mix",
                            intArrayOf(0xFF5E5CE6.toInt(), 0xFF0A84FF.toInt(), 0xFF1C1C3A.toInt())
                        )
                    ).map { (mixId, label, palette) ->
                        val coverUrl = AndroidAutoMediaItems.gradientCoverUri(
                            context = mixAppCtx,
                            fileName = "${mixId}_cover_v4.png",
                            label = label,
                            colors = palette
                        )?.toString()
                        AndroidAutoMediaItems.playableItem(
                            id = mixId,
                            title = label,
                            artist = "",
                            album = "",
                            artworkUrl = coverUrl,
                            groupTitle = null
                        ).buildUpon()
                            .setMediaId(mixId)
                            .build()
                    }
                    val radios = JellyfinManager.getRadioStations().map { station ->
                        AndroidAutoMediaItems.playableItem(
                            id = station.id.toString(),
                            title = station.title,
                            artist = station.artist,
                            album = station.albumTitle,
                            artworkUrl = station.imageUrl,
                            groupTitle = "Radios"
                        )
                    }
                    val moods = JellyfinManager.getMoodPlaylists().map { playlist ->
                        val itemExtras = android.os.Bundle().apply {
                            putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, "Moods")
                            putInt(
                                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                            )
                        }
                        val metadata = MediaMetadata.Builder()
                            .setTitle(playlist.title)
                            .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                            .setArtworkUri(playlist.imageUrl?.takeIf { it.isNotBlank() }?.let { android.net.Uri.parse(it) })
                            .setIsBrowsable(false)
                            .setIsPlayable(true)
                            .setExtras(itemExtras)
                            .build()
                        MediaItem.Builder()
                            .setMediaId("${AndroidAutoMediaItems.PREFIX_SHUFFLE}${AndroidAutoMediaItems.PREFIX_PLAYLIST}${playlist.id}")
                            .setMediaMetadata(metadata)
                            .build()
                    }
                    val homeAppCtx = context.applicationContext
                    val browseShortcuts = listOf(
                        AndroidAutoMediaItems.browsableItem(
                            mediaId = AndroidAutoMediaItems.SECTION_ARTISTS,
                            title = "Artists",
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                            artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                context = homeAppCtx,
                                fileName = "${AndroidAutoMediaItems.SECTION_ARTISTS}_cover_v4.png",
                                label = "Artists",
                                colors = intArrayOf(0xFF30D158.toInt(), 0xFF0A84FF.toInt(), 0xFF12263A.toInt())
                            )?.toString(),
                            groupTitle = null,
                            childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                            childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                        ),
                        AndroidAutoMediaItems.browsableItem(
                            mediaId = AndroidAutoMediaItems.SECTION_ALBUMS,
                            title = "Albums",
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                            artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                context = homeAppCtx,
                                fileName = "${AndroidAutoMediaItems.SECTION_ALBUMS}_cover_v4.png",
                                label = "Albums",
                                colors = intArrayOf(0xFFBF5AF2.toInt(), 0xFFFF375F.toInt(), 0xFF2B133D.toInt())
                            )?.toString(),
                            groupTitle = null,
                            childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                            childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                        )
                    )
                    val recentlyPlayed = JellyfinManager.getRecentlyPlayedAlbums(limit = 4).map { album ->
                        AndroidAutoMediaItems.browsableItem(
                            mediaId = "${AndroidAutoMediaItems.PREFIX_ALBUM}${album.id}",
                            title = album.title,
                            mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                            subtitle = album.artist,
                            artworkUrl = album.imageUrl,
                            groupTitle = "Recently Played"
                        )
                    }
                    val availablePlaylists = dao.getAllPlaylistsOnce().ifEmpty {
                        JellyfinManager.getPlaylists(forceNetwork = true).map { pl ->
                            PlaylistEntity(
                                id = pl.id.toString(),
                                title = pl.title,
                                songCount = pl.songCount,
                                imageUrl = pl.imageUrl
                            )
                        }
                    }
                    val lastPlayedByTrackId = dao.getAllTracksOnce()
                        .filter { it.lastPlayedEpoch > 0L }
                        .associate { it.id.lowercase() to it.lastPlayedEpoch }
                    val rankedPlaylists = if (lastPlayedByTrackId.isEmpty()) {
                        emptyList()
                    } else {
                        availablePlaylists
                            .mapNotNull { playlist ->
                                val latestPlay = dao.getPlaylistTrackLinksOnce(playlist.id)
                                    .maxOfOrNull { link ->
                                        lastPlayedByTrackId[link.trackId.lowercase()] ?: 0L
                                    } ?: 0L
                                if (latestPlay > 0L) latestPlay to playlist else null
                            }
                            .sortedByDescending { it.first }
                            .map { it.second }
                    }
                    val recentlyPlayedPlaylists = rankedPlaylists
                        .ifEmpty { availablePlaylists }
                        .take(4)
                        .map { playlist ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_PLAYLIST}${playlist.id}",
                                title = playlist.title,
                                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                artworkUrl = playlist.imageUrl,
                                groupTitle = "Recently Played Playlists"
                            )
                        }
                    mixShortcuts + browseShortcuts + recentlyPlayed + recentlyPlayedPlaylists + radios + moods
                }
                parentId == AndroidAutoMediaItems.SECTION_ARTISTS -> {
                    val cachedArtists = dao.getAllArtistsOnce()
                    if (cachedArtists.isNotEmpty()) {
                        cachedArtists.map { artist ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_ARTIST}${artist.id}|${artist.name}",
                                title = artist.name,
                                mediaType = MediaMetadata.MEDIA_TYPE_ARTIST,
                                artworkUrl = artist.imageUrl,
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        }
                    } else {
                        JellyfinManager.getArtists(forceNetwork = true).map { artist ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_ARTIST}${artist.id}|${artist.name}",
                                title = artist.name,
                                mediaType = MediaMetadata.MEDIA_TYPE_ARTIST,
                                artworkUrl = artist.imageUrl,
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        }
                    }
                }
                parentId.startsWith(AndroidAutoMediaItems.PREFIX_ARTIST) -> {
                    val rawArtist = parentId.removePrefix(AndroidAutoMediaItems.PREFIX_ARTIST)
                    val artistUuid = rawArtist.substringBefore('|')
                        .takeIf { rawArtist.contains('|') }
                        ?.let { runCatching { java.util.UUID.fromString(it) }.getOrNull() }
                    val artistName = if (rawArtist.contains('|')) rawArtist.substringAfter('|') else rawArtist
                    val sectionOrder = listOf(
                        ReleaseCategory.ALBUM to "Albums",
                        ReleaseCategory.MIXTAPE to "Mixtapes",
                        ReleaseCategory.SINGLE_EP to "Singles & EPs",
                        ReleaseCategory.COMPILATION_SOUNDTRACK to "Compilations"
                    )
                    val releases = dao.getAlbumsByArtistLocal(artistName)
                        .sortedWith(
                            compareByDescending<AlbumEntity> { it.premiereDateEpoch }
                                .thenByDescending { it.productionYear }
                        )
                    val localTracks = dao.getTracksByArtistLocal(artistName)
                    if (releases.isNotEmpty() || localTracks.isNotEmpty()) {
                        val byCategory = releases.groupBy { entity ->
                            runCatching { ReleaseCategory.valueOf(entity.releaseCategory) }
                                .getOrDefault(ReleaseCategory.ALBUM)
                        }
                        val artistReleases = sectionOrder.flatMap { (category, sectionTitle) ->
                            byCategory[category].orEmpty().map { album ->
                                AndroidAutoMediaItems.browsableItem(
                                    mediaId = "${AndroidAutoMediaItems.PREFIX_ALBUM}${album.id}",
                                    title = album.title,
                                    mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                                    subtitle = album.productionYear.takeIf { it > 0 }?.toString() ?: album.artistName,
                                    artworkUrl = album.imageUrl,
                                    groupTitle = sectionTitle
                                )
                            }
                        }
                        val artistSongs = localTracks.map { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id,
                                title = track.title,
                                artist = track.artist,
                                album = track.albumTitle,
                                artworkUrl = track.imageUrl,
                                groupTitle = "Songs"
                            )
                        }
                        artistReleases + artistSongs
                    } else {
                        val detail = JellyfinManager.getArtistDetails(
                            artistId = artistUuid,
                            artistName = artistName,
                            forceNetwork = true
                        )
                        val byCategory = detail?.albums.orEmpty().groupBy { it.releaseCategory }
                        val remoteReleases = sectionOrder.flatMap { (category, sectionTitle) ->
                            byCategory[category].orEmpty().map { album ->
                                AndroidAutoMediaItems.browsableItem(
                                    mediaId = "${AndroidAutoMediaItems.PREFIX_ALBUM}${album.id}",
                                    title = album.title,
                                    mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                                    subtitle = album.artist,
                                    artworkUrl = album.imageUrl,
                                    groupTitle = sectionTitle
                                )
                            }
                        }
                        val remoteSongs = detail?.topSongs.orEmpty().map { song ->
                            AndroidAutoMediaItems.playableItem(
                                id = song.id.toString(),
                                title = song.title,
                                artist = song.artist,
                                album = song.albumTitle,
                                artworkUrl = song.imageUrl,
                                groupTitle = "Songs"
                            )
                        }
                        remoteReleases + remoteSongs
                    }
                }
                parentId == AndroidAutoMediaItems.SECTION_SONGS -> {
                    val cachedTracks = dao.getAllTracksOnce()
                        .filterNot { it.albumTitle.equals("Radio", ignoreCase = true) }
                    if (cachedTracks.isNotEmpty()) {
                        cachedTracks.map { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id,
                                title = track.title,
                                artist = track.artist,
                                album = track.albumTitle,
                                artworkUrl = track.imageUrl
                            )
                        }
                    } else {
                        JellyfinManager.getAllSongs(forceNetwork = true)
                            .filterNot { it.albumTitle.equals("Radio", ignoreCase = true) }
                            .map { track ->
                                AndroidAutoMediaItems.playableItem(
                                    id = track.id.toString(),
                                    title = track.title,
                                    artist = track.artist,
                                    album = track.albumTitle,
                                    artworkUrl = track.imageUrl
                                )
                            }
                    }
                }
                parentId == AndroidAutoMediaItems.SECTION_RADIOS -> JellyfinManager.getRadioStations().map { station ->
                    AndroidAutoMediaItems.playableItem(
                        id = station.id.toString(),
                        title = station.title,
                        artist = station.artist,
                        album = station.albumTitle,
                        artworkUrl = station.imageUrl
                    )
                }
                parentId == AndroidAutoMediaItems.SECTION_MOODS -> JellyfinManager.getMoodPlaylists().map { playlist ->
                    val itemExtras = android.os.Bundle().apply {
                        putInt(
                            MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                            MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                        )
                    }
                    val metadata = MediaMetadata.Builder()
                        .setTitle(playlist.title)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                        .setArtworkUri(playlist.imageUrl?.takeIf { it.isNotBlank() }?.let { android.net.Uri.parse(it) })
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setExtras(itemExtras)
                        .build()
                    MediaItem.Builder()
                        .setMediaId("${AndroidAutoMediaItems.PREFIX_SHUFFLE}${AndroidAutoMediaItems.PREFIX_PLAYLIST}${playlist.id}")
                        .setMediaMetadata(metadata)
                        .build()
                }
                parentId == AndroidAutoMediaItems.TAB_ALBUMS -> {
                    val appCtx = context.applicationContext
                    val shortcuts = buildList {
                        add(
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = AndroidAutoMediaItems.SECTION_ARTISTS,
                                title = "Artists",
                                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                                artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                    context = appCtx,
                                    fileName = "${AndroidAutoMediaItems.SECTION_ARTISTS}_cover_v1.png",
                                    label = "Artists",
                                    colors = intArrayOf(0xFF30D158.toInt(), 0xFF0A84FF.toInt(), 0xFF12263A.toInt())
                                )?.toString(),
                                groupTitle = "Shortcuts",
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        )
                        add(
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = AndroidAutoMediaItems.SECTION_ALBUMS,
                                title = "Albums",
                                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                                artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                    context = appCtx,
                                    fileName = "${AndroidAutoMediaItems.SECTION_ALBUMS}_cover_v1.png",
                                    label = "Albums",
                                    colors = intArrayOf(0xFFBF5AF2.toInt(), 0xFFFF375F.toInt(), 0xFF2B133D.toInt())
                                )?.toString(),
                                groupTitle = "Shortcuts",
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        )
                        add(
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = AndroidAutoMediaItems.SECTION_SONGS,
                                title = "Songs",
                                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                                artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                    context = appCtx,
                                    fileName = "${AndroidAutoMediaItems.SECTION_SONGS}_cover_v1.png",
                                    label = "Songs",
                                    colors = intArrayOf(0xFFFF9F0A.toInt(), 0xFFFF375F.toInt(), 0xFF3A161E.toInt())
                                )?.toString(),
                                groupTitle = "Shortcuts",
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        )
                        add(
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = AndroidAutoMediaItems.TAB_PLAYLISTS,
                                title = "Playlists",
                                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                                artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                    context = appCtx,
                                    fileName = "${AndroidAutoMediaItems.TAB_PLAYLISTS}_cover_v1.png",
                                    label = "Playlists",
                                    colors = intArrayOf(0xFF64D2FF.toInt(), 0xFF5E5CE6.toInt(), 0xFF1A1D3D.toInt())
                                )?.toString(),
                                groupTitle = "Shortcuts",
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        )
                    }
                    val recentlyAdded = dao.getRecentAlbumsOnce(12).map { album ->
                        AndroidAutoMediaItems.browsableItem(
                            mediaId = "${AndroidAutoMediaItems.PREFIX_ALBUM}${album.id}",
                            title = album.title,
                            mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                            subtitle = album.artistName,
                            artworkUrl = album.imageUrl,
                            groupTitle = "Recently Added"
                        )
                    }
                    shortcuts + recentlyAdded
                }
                parentId == AndroidAutoMediaItems.SECTION_ALBUMS -> {
                    val cachedAlbums = dao.getAllAlbumsOnce()
                    if (cachedAlbums.isNotEmpty()) {
                        cachedAlbums.map { album ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_ALBUM}${album.id}",
                                title = album.title,
                                mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                                subtitle = album.artistName,
                                artworkUrl = album.imageUrl
                            )
                        }
                    } else {
                        JellyfinManager.getAlbums(forceNetwork = true).map { album ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_ALBUM}${album.id}",
                                title = album.title,
                                mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                                subtitle = album.artist,
                                artworkUrl = album.imageUrl
                            )
                        }
                    }
                }
                parentId == AndroidAutoMediaItems.TAB_PLAYLISTS -> {
                    val cachedPlaylists = dao.getAllPlaylistsOnce()
                    if (cachedPlaylists.isNotEmpty()) {
                        cachedPlaylists.map { playlist ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_PLAYLIST}${playlist.id}",
                                title = playlist.title,
                                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                artworkUrl = playlist.imageUrl
                            )
                        }
                    } else {
                        JellyfinManager.getPlaylists(forceNetwork = true).map { playlist ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_PLAYLIST}${playlist.id}",
                                title = playlist.title,
                                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                artworkUrl = playlist.imageUrl
                            )
                        }
                    }
                }
                parentId == AndroidAutoMediaItems.TAB_DOWNLOADS -> {
                    val dlAppCtx = context.applicationContext
                    DownloadManager.init(dlAppCtx)
                    buildList {
                        add(
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = AndroidAutoMediaItems.SECTION_DL_ARTISTS,
                                title = "Artists",
                                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS,
                                artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                    context = dlAppCtx,
                                    fileName = "${AndroidAutoMediaItems.SECTION_ARTISTS}_cover_v4.png",
                                    label = "Artists",
                                    colors = intArrayOf(0xFF30D158.toInt(), 0xFF0A84FF.toInt(), 0xFF12263A.toInt())
                                )?.toString(),
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        )
                        add(
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = AndroidAutoMediaItems.SECTION_DL_ALBUMS,
                                title = "Albums",
                                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS,
                                artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                    context = dlAppCtx,
                                    fileName = "${AndroidAutoMediaItems.SECTION_ALBUMS}_cover_v4.png",
                                    label = "Albums",
                                    colors = intArrayOf(0xFFBF5AF2.toInt(), 0xFFFF375F.toInt(), 0xFF2B133D.toInt())
                                )?.toString(),
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        )
                        add(
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = AndroidAutoMediaItems.SECTION_DL_PLAYLISTS,
                                title = "Playlists",
                                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS,
                                artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                    context = dlAppCtx,
                                    fileName = "${AndroidAutoMediaItems.TAB_PLAYLISTS}_cover_v1.png",
                                    label = "Playlists",
                                    colors = intArrayOf(0xFF64D2FF.toInt(), 0xFF5E5CE6.toInt(), 0xFF1A1D3D.toInt())
                                )?.toString(),
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        )
                        add(
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = AndroidAutoMediaItems.SECTION_DL_SONGS,
                                title = "Songs",
                                mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED,
                                artworkUrl = AndroidAutoMediaItems.gradientCoverUri(
                                    context = dlAppCtx,
                                    fileName = "${AndroidAutoMediaItems.SECTION_SONGS}_cover_v1.png",
                                    label = "Songs",
                                    colors = intArrayOf(0xFFFF9F0A.toInt(), 0xFFFF375F.toInt(), 0xFF3A161E.toInt())
                                )?.toString(),
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        )
                        val offlineTracks = DownloadManager.downloadedTracks.values
                            .filterNot { it.isVideo }
                        val downloadedMsByTrackId = offlineTracks.associate {
                            it.id.toString().lowercase() to (DownloadManager.downloadOrderMs[it.id] ?: 0L)
                        }
                        val recentAlbums = offlineTracks
                            .filter { it.albumId != null && it.albumTitle.isNotBlank() }
                            .groupBy { it.albumId!! }
                            .values
                            .map { group ->
                                val newestMs = group.maxOf { DownloadManager.downloadOrderMs[it.id] ?: 0L }
                                val first = group.first()
                                val saved = first.albumId?.let { DownloadManager.getOfflineAlbumDetail(it) }
                                newestMs to AndroidAutoMediaItems.browsableItem(
                                    mediaId = "${AndroidAutoMediaItems.PREFIX_DL_ALBUM}${first.albumId}",
                                    title = saved?.title?.takeIf { it.isNotBlank() } ?: first.albumTitle,
                                    mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                                    subtitle = saved?.artistName?.takeIf { it.isNotBlank() } ?: first.artist,
                                    artworkUrl = saved?.imageUrl?.takeIf { it.isNotBlank() } ?: first.imageUrl,
                                    groupTitle = "Recently Downloaded"
                                )
                            }
                        val recentPlaylists = if (downloadedMsByTrackId.isEmpty()) {
                            emptyList()
                        } else {
                            dao.getAllPlaylistsOnce().mapNotNull { playlist ->
                                val newestMs = dao.getPlaylistTrackLinksOnce(playlist.id)
                                    .mapNotNull { link -> downloadedMsByTrackId[link.trackId.lowercase()] }
                                    .maxOrNull() ?: return@mapNotNull null
                                newestMs to AndroidAutoMediaItems.browsableItem(
                                    mediaId = "${AndroidAutoMediaItems.PREFIX_DL_PLAYLIST}${playlist.id}",
                                    title = playlist.title,
                                    mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                    artworkUrl = playlist.imageUrl,
                                    groupTitle = "Recently Downloaded"
                                )
                            }
                        }
                        addAll(
                            (recentAlbums + recentPlaylists)
                                .sortedByDescending { it.first }
                                .take(8)
                                .map { it.second }
                        )
                    }
                }
                parentId == AndroidAutoMediaItems.SECTION_DL_ARTISTS -> {
                    DownloadManager.init(context.applicationContext)
                    val knownArt = dao.getAllArtistsOnce().associate { it.name.lowercase() to it.imageUrl }
                    DownloadManager.downloadedTracks.values
                        .filterNot { it.isVideo }
                        .groupBy { track ->
                            val albumArtist = track.albumId?.let {
                                DownloadManager.getOfflineAlbumDetail(it)?.artistName
                            }
                            (albumArtist?.takeIf { it.isNotBlank() } ?: track.artist).trim()
                        }
                        .entries
                        .filter { it.key.isNotEmpty() }
                        .sortedBy { it.key.lowercase() }
                        .map { (artistName, artistTracks) ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_DL_ARTIST}$artistName",
                                title = artistName,
                                mediaType = MediaMetadata.MEDIA_TYPE_ARTIST,
                                artworkUrl = knownArt[artistName.lowercase()] ?: artistTracks.firstOrNull()?.imageUrl,
                                childBrowsableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
                                childPlayableStyle = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                            )
                        }
                }
                parentId.startsWith(AndroidAutoMediaItems.PREFIX_DL_ARTIST) -> {
                    DownloadManager.init(context.applicationContext)
                    val artistName = parentId.removePrefix(AndroidAutoMediaItems.PREFIX_DL_ARTIST)
                    DownloadManager.downloadedTracks.values
                        .filter { track ->
                            if (track.isVideo) return@filter false
                            val albumArtist = track.albumId?.let {
                                DownloadManager.getOfflineAlbumDetail(it)?.artistName
                            }
                            (albumArtist?.takeIf { it.isNotBlank() } ?: track.artist)
                                .trim()
                                .equals(artistName, ignoreCase = true)
                        }
                        .sortedBy { it.title.lowercase() }
                        .map { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id.toString(),
                                title = track.title,
                                artist = track.artist,
                                album = track.albumTitle,
                                artworkUrl = track.imageUrl
                            )
                        }
                }
                parentId == AndroidAutoMediaItems.SECTION_DL_ALBUMS -> {
                    DownloadManager.init(context.applicationContext)
                    DownloadManager.downloadedTracks.values
                        .filter { !it.isVideo && it.albumId != null && it.albumTitle.isNotBlank() }
                        .groupBy { it.albumId!! }
                        .values
                        .sortedBy { group ->
                            val first = group.first()
                            val saved = first.albumId?.let { DownloadManager.getOfflineAlbumDetail(it) }
                            (saved?.title?.takeIf { it.isNotBlank() } ?: first.albumTitle).lowercase()
                        }
                        .map { group ->
                            val first = group.first()
                            val saved = first.albumId?.let { DownloadManager.getOfflineAlbumDetail(it) }
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_DL_ALBUM}${first.albumId}",
                                title = saved?.title?.takeIf { it.isNotBlank() } ?: first.albumTitle,
                                mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                                subtitle = saved?.artistName?.takeIf { it.isNotBlank() } ?: first.artist,
                                artworkUrl = saved?.imageUrl?.takeIf { it.isNotBlank() } ?: first.imageUrl
                            )
                        }
                }
                parentId.startsWith(AndroidAutoMediaItems.PREFIX_DL_ALBUM) -> {
                    DownloadManager.init(context.applicationContext)
                    val albumIdStr = parentId.removePrefix(AndroidAutoMediaItems.PREFIX_DL_ALBUM)
                    DownloadManager.downloadedTracks.values
                        .filter { !it.isVideo && it.albumId?.toString().equals(albumIdStr, ignoreCase = true) }
                        .sortedWith(compareBy({ it.discNumber }, { it.trackNumber }, { it.title }))
                        .map { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id.toString(),
                                title = track.title,
                                artist = track.artist,
                                album = track.albumTitle,
                                artworkUrl = track.imageUrl
                            )
                        }
                }
                parentId == AndroidAutoMediaItems.SECTION_DL_PLAYLISTS -> {
                    DownloadManager.init(context.applicationContext)
                    val offlineIds = DownloadManager.downloadedTracks.values
                        .filterNot { it.isVideo }
                        .map { it.id.toString().lowercase() }
                        .toSet()
                    dao.getAllPlaylistsOnce()
                        .filter { pl ->
                            dao.getPlaylistTrackLinksOnce(pl.id).any { it.trackId.lowercase() in offlineIds }
                        }
                        .map { playlist ->
                            AndroidAutoMediaItems.browsableItem(
                                mediaId = "${AndroidAutoMediaItems.PREFIX_DL_PLAYLIST}${playlist.id}",
                                title = playlist.title,
                                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST,
                                artworkUrl = playlist.imageUrl
                            )
                        }
                }
                parentId.startsWith(AndroidAutoMediaItems.PREFIX_DL_PLAYLIST) -> {
                    DownloadManager.init(context.applicationContext)
                    val playlistId = parentId.removePrefix(AndroidAutoMediaItems.PREFIX_DL_PLAYLIST)
                    val offlineById = DownloadManager.downloadedTracks.values
                        .filterNot { it.isVideo }
                        .associateBy { it.id.toString().lowercase() }
                    dao.getPlaylistTrackLinksOnce(playlistId).mapNotNull { link ->
                        offlineById[link.trackId.lowercase()]?.let { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id.toString(),
                                title = track.title,
                                artist = track.artist,
                                album = track.albumTitle,
                                artworkUrl = track.imageUrl
                            )
                        }
                    }
                }
                parentId == AndroidAutoMediaItems.SECTION_DL_SONGS -> {
                    DownloadManager.init(context.applicationContext)
                    DownloadManager.downloadedTracks.values
                        .filterNot { it.isVideo }
                        .sortedByDescending { DownloadManager.downloadOrderMs[it.id] ?: 0L }
                        .map { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id.toString(),
                                title = track.title,
                                artist = track.artist,
                                album = track.albumTitle,
                                artworkUrl = track.imageUrl
                            )
                        }
                }
                parentId.startsWith(AndroidAutoMediaItems.PREFIX_ALBUM) -> {
                    val albumId = parentId.removePrefix(AndroidAutoMediaItems.PREFIX_ALBUM)
                    val cachedTracks = dao.getTracksForAlbumOnce(albumId)
                    if (cachedTracks.isNotEmpty()) {
                        cachedTracks.map { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id,
                                title = track.title,
                                artist = track.artist,
                                album = track.albumTitle,
                                artworkUrl = track.imageUrl
                            )
                        }
                    } else {
                        val uuid = runCatching { java.util.UUID.fromString(albumId) }.getOrNull()
                        val detail = uuid?.let {
                            JellyfinManager.getAlbumDetails(it, forceNetwork = true)
                        }
                        detail?.tracks.orEmpty().map { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id.toString(),
                                title = track.title,
                                artist = track.artist,
                                album = detail?.title ?: "",
                                artworkUrl = detail?.imageUrl
                            )
                        }
                    }
                }
                parentId.startsWith(AndroidAutoMediaItems.PREFIX_PLAYLIST) -> {
                    val playlistId = parentId.removePrefix(AndroidAutoMediaItems.PREFIX_PLAYLIST)
                    val links = dao.getPlaylistTrackLinksOnce(playlistId)
                    if (links.isNotEmpty()) {
                        val tracksById = dao.getAllTracksOnce().associateBy { it.id.lowercase() }
                        links.mapNotNull { link ->
                            tracksById[link.trackId.lowercase()]?.let { track ->
                                AndroidAutoMediaItems.playableItem(
                                    id = track.id,
                                    title = track.title,
                                    artist = track.artist,
                                    album = track.albumTitle,
                                    artworkUrl = track.imageUrl
                                )
                            }
                        }
                    } else {
                        val uuid = runCatching { java.util.UUID.fromString(playlistId) }.getOrNull()
                        uuid?.let { JellyfinManager.getPlaylistDetails(it)?.tracks }.orEmpty().map { track ->
                            AndroidAutoMediaItems.playableItem(
                                id = track.id.toString(),
                                title = track.title,
                                artist = track.artist,
                                album = track.albumTitle,
                                artworkUrl = track.imageUrl
                            )
                        }
                    }
                }
                else -> emptyList()
            }
            // Remember which list each song came from, so tapping it queues that list
            val tagged = items.map { item ->
                if (item.mediaMetadata.isPlayable == true &&
                    !item.mediaId.startsWith(AndroidAutoMediaItems.PREFIX_SHUFFLE) &&
                    item.mediaId != AndroidAutoMediaItems.MIX_TRACK &&
                    item.mediaId != AndroidAutoMediaItems.MIX_ALBUM
                ) {
                    item.buildUpon()
                        .setMediaId("${item.mediaId}${AndroidAutoMediaItems.IN_LIST}$parentId")
                        .build()
                } else item
            }
            val canShuffle = tagged.size > 1 && (
                    parentId.startsWith(AndroidAutoMediaItems.PREFIX_ALBUM) ||
                            parentId.startsWith(AndroidAutoMediaItems.PREFIX_DL_ALBUM) ||
                            parentId.startsWith(AndroidAutoMediaItems.PREFIX_DL_ARTIST) ||
                            parentId.startsWith(AndroidAutoMediaItems.PREFIX_DL_PLAYLIST) ||
                            parentId.startsWith(AndroidAutoMediaItems.PREFIX_PLAYLIST) ||
                            parentId == AndroidAutoMediaItems.SECTION_DL_SONGS ||
                            parentId == AndroidAutoMediaItems.SECTION_SONGS ||
                            parentId.startsWith(AndroidAutoMediaItems.PREFIX_MOOD)
                    )
            ImmutableList.copyOf(
                if (canShuffle) listOf(AndroidAutoMediaItems.shuffleItem(parentId)) + tagged else tagged
            )
        }.getOrElse { ImmutableList.of() }
    }
}
