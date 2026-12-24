@file:Suppress("PackageDirectoryMismatch")

package com.switchlanez08.lunarmusic

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import org.jellyfin.sdk.model.UUID

internal object AndroidAutoResolver {
    @OptIn(UnstableApi::class)
    suspend fun resolvePlayableItems(
        context: Context,
        requestedItems: List<MediaItem>
    ): List<MediaItem> {
        val dao = runCatching {
            MusicDatabase.getInstance(context.applicationContext).musicDao()
        }.getOrNull()
        val tracksById = runCatching {
            dao?.getAllTracksOnce()?.associateBy { it.id.lowercase() }.orEmpty()
        }.getOrDefault(emptyMap())

        return requestedItems.map { item ->
            val rawId = AndroidAutoMediaItems.trackId(item.mediaId)
            val uuid = runCatching { UUID.fromString(rawId) }.getOrNull()
            val localUri = uuid?.let { DownloadManager.getLocalFile(it) }?.let { Uri.fromFile(it) }
            val streamUri = localUri ?: uuid?.let { id ->
                val baseUrl = JellyfinManager.api?.baseUrl?.trimEnd('/')
                val token = JellyfinManager.api?.accessToken
                if (!baseUrl.isNullOrBlank() && !token.isNullOrBlank()) {
                    Uri.parse("$baseUrl/Audio/$id/stream?static=true&api_key=$token")
                } else {
                    Log.e("AutoResolve", "Missing Jellyfin session (baseUrl=${baseUrl != null}, token=${token != null}) for id=$id")
                    null
                }
            }
            Log.d("AutoResolve", "mediaId=${item.mediaId} -> local=${localUri != null} hasUri=${streamUri != null}")
            val entity = tracksById[rawId.lowercase()]
            val downloaded = uuid?.let { DownloadManager.getOfflineTrack(it) }
            val artUrl = downloaded?.imageUrl ?: entity?.imageUrl
            val isExplicit = downloaded?.isExplicit ?: entity?.isExplicit ?: false
            val qualityBadge = downloaded?.losslessLabel ?: entity?.losslessLabel
            val extras = Bundle(item.mediaMetadata.extras ?: Bundle.EMPTY).apply {
                if (isExplicit) {
                    putLong(
                        androidx.media3.session.MediaConstants.EXTRAS_KEY_IS_EXPLICIT,
                        androidx.media3.session.MediaConstants.EXTRAS_VALUE_ATTRIBUTE_PRESENT
                    )
                }
            }
            val metadata = item.mediaMetadata.buildUpon()
                .setTitle(item.mediaMetadata.title ?: downloaded?.title ?: entity?.title)
                .setArtist(item.mediaMetadata.artist ?: downloaded?.artist ?: entity?.artist)
                .setAlbumTitle(item.mediaMetadata.albumTitle ?: downloaded?.albumTitle ?: entity?.albumTitle)
                .setSubtitle(qualityBadge)
                .setArtworkUri(item.mediaMetadata.artworkUri ?: artUrl?.let { Uri.parse(it) })
                .setExtras(extras)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build()

            item.buildUpon()
                .setMediaId(
                    if (item.mediaId.startsWith(AndroidAutoMediaItems.PREFIX_TRACK)) {
                        "${AndroidAutoMediaItems.PREFIX_TRACK}$rawId"
                    } else item.mediaId
                )
                .setUri(streamUri ?: item.localConfiguration?.uri)
                .setMediaMetadata(metadata)
                .build()
        }
    }

    suspend fun resolveWithAlbumQueue(
        context: Context,
        requestedItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long
    ): androidx.media3.session.MediaSession.MediaItemsWithStartPosition {
        val single = requestedItems.singleOrNull()
        if (single != null) {
            val id = single.mediaId
            val query = single.requestMetadata.searchQuery
            if (id == AndroidAutoMediaItems.MIX_TRACK || id == AndroidAutoMediaItems.MIX_ALBUM) {
                val dao = runCatching {
                    MusicDatabase.getInstance(context.applicationContext).musicDao()
                }.getOrNull()
                val seedRawId = if (id == AndroidAutoMediaItems.MIX_TRACK) {
                    PlayerManager.currentTrack
                        ?.takeUnless { it.albumTitle.equals("Radio", ignoreCase = true) }
                        ?.id
                        ?.toString()
                        ?: runCatching {
                            dao?.getAllTracksOnce()
                                .orEmpty()
                                .filterNot { it.albumTitle.equals("Radio", ignoreCase = true) }
                                .randomOrNull()
                                ?.id
                        }.getOrNull()
                } else {
                    val activeTrack = PlayerManager.currentTrack
                        ?.takeUnless { it.albumTitle.equals("Radio", ignoreCase = true) }
                    activeTrack?.albumId?.toString()
                        ?: activeTrack?.id?.toString()?.let { activeId ->
                            runCatching {
                                dao?.getAllTracksOnce()
                                    .orEmpty()
                                    .firstOrNull { it.id.equals(activeId, ignoreCase = true) }
                                    ?.albumId
                                    ?.takeIf { it.isNotBlank() }
                            }.getOrNull()
                        }
                        ?: runCatching {
                            dao?.getAllAlbumsOnce().orEmpty().randomOrNull()?.id
                        }.getOrNull()
                }
                val seedUuid = seedRawId?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                val mixItems = seedUuid?.let { JellyfinManager.getInstantMixTracks(it) }.orEmpty().map { track ->
                    AndroidAutoMediaItems.playableItem(
                        id = track.id.toString(),
                        title = track.title,
                        artist = track.artist,
                        album = track.albumTitle,
                        artworkUrl = track.imageUrl
                    )
                }
                return queue(context, mixItems, 0, androidx.media3.common.C.TIME_UNSET)
            }
            if (id.startsWith(AndroidAutoMediaItems.PREFIX_SHUFFLE)) {
                val parent = id.removePrefix(AndroidAutoMediaItems.PREFIX_SHUFFLE)
                return queue(context, tracksIn(context, parent).shuffled(), 0, androidx.media3.common.C.TIME_UNSET)
            }
            if (id.contains(AndroidAutoMediaItems.IN_LIST)) {
                val tracks = tracksIn(context, id.substringAfter(AndroidAutoMediaItems.IN_LIST))
                val index = tracks.indexOfFirst {
                    AndroidAutoMediaItems.trackId(it.mediaId) == AndroidAutoMediaItems.trackId(id)
                }
                if (index >= 0) return queue(context, tracks, index, startPositionMs)
            }
            if (id.isEmpty() && query != null) {
                return queue(context, voiceQueue(context, query), 0, androidx.media3.common.C.TIME_UNSET)
            }
            val rawId = AndroidAutoMediaItems.trackId(id)
            val dao = runCatching {
                MusicDatabase.getInstance(context.applicationContext).musicDao()
            }.getOrNull()
            val allTracks = runCatching { dao?.getAllTracksOnce().orEmpty() }.getOrDefault(emptyList())
            val tapped = allTracks.firstOrNull { it.id.equals(rawId, ignoreCase = true) }
            val albumId = tapped?.albumId
            if (!albumId.isNullOrBlank()) {
                val albumTracks = runCatching { dao?.getTracksForAlbumOnce(albumId).orEmpty() }
                    .getOrDefault(emptyList())
                if (albumTracks.size > 1) {
                    val siblingItems = albumTracks.map { track ->
                        AndroidAutoMediaItems.playableItem(
                            id = track.id,
                            title = track.title,
                            artist = track.artist,
                            album = track.albumTitle,
                            artworkUrl = track.imageUrl
                        )
                    }
                    val resolvedAlbum = resolvePlayableItems(context, siblingItems)
                    val tappedIndex = albumTracks.indexOfFirst { it.id.equals(rawId, ignoreCase = true) }
                        .coerceAtLeast(0)
                    return androidx.media3.session.MediaSession.MediaItemsWithStartPosition(
                        resolvedAlbum,
                        tappedIndex,
                        startPositionMs
                    )
                }
            }
        }
        val resolved = resolvePlayableItems(context, requestedItems)
        return androidx.media3.session.MediaSession.MediaItemsWithStartPosition(
            resolved,
            startIndex.coerceAtLeast(0),
            startPositionMs
        )
    }

    private suspend fun queue(
        context: Context,
        items: List<MediaItem>,
        index: Int,
        positionMs: Long
    ) = androidx.media3.session.MediaSession.MediaItemsWithStartPosition(
        resolvePlayableItems(context, items),
        index,
        positionMs
    )

    private suspend fun tracksIn(context: Context, parentId: String): List<MediaItem> =
        AndroidAutoBrowser.getChildren(context, parentId).filter {
            it.mediaMetadata.isPlayable == true &&
                    !it.mediaId.startsWith(AndroidAutoMediaItems.PREFIX_SHUFFLE)
        }

    // "Play <something> on Lunar Music"
    private suspend fun voiceQueue(context: Context, query: String): List<MediaItem> {
        if (query.isBlank()) {
            return tracksIn(context, AndroidAutoMediaItems.TAB_DOWNLOADS).shuffled()
        }
        val results = AndroidAutoSearch.search(context, query)
        val (lists, songs) = results.partition { it.mediaMetadata.isBrowsable == true }
        val exact = lists.firstOrNull {
            it.mediaMetadata.title.toString().equals(query.trim(), ignoreCase = true)
        }
        return when {
            exact != null -> tracksIn(context, exact.mediaId)
            songs.isNotEmpty() -> songs
            else -> lists.firstOrNull()?.let { tracksIn(context, it.mediaId) }.orEmpty()
        }
    }
}
