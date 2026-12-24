@file:Suppress("PackageDirectoryMismatch")

package com.switchlanez08.lunarmusic

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.google.common.collect.ImmutableList

internal object AndroidAutoSearch {
    suspend fun search(context: Context, query: String): ImmutableList<MediaItem> {
        val clean = query.trim()
        if (clean.isEmpty()) return ImmutableList.of()
        return runCatching {
            val dao = MusicDatabase.getInstance(context.applicationContext).musicDao()
            val tracks = dao.searchTracksLocal(clean).map { track ->
                AndroidAutoMediaItems.playableItem(
                    id = track.id,
                    title = track.title,
                    artist = track.artist,
                    album = track.albumTitle,
                    artworkUrl = track.imageUrl
                )
            }
            val albums = dao.searchAlbumsLocal(clean).map { album ->
                AndroidAutoMediaItems.browsableItem(
                    mediaId = "${AndroidAutoMediaItems.PREFIX_ALBUM}${album.id}",
                    title = album.title,
                    mediaType = MediaMetadata.MEDIA_TYPE_ALBUM,
                    subtitle = album.artistName,
                    artworkUrl = album.imageUrl
                )
            }
            val playlists = dao.searchPlaylistsLocal(clean).map { playlist ->
                AndroidAutoMediaItems.browsableItem(
                    mediaId = "${AndroidAutoMediaItems.PREFIX_PLAYLIST}${playlist.id}",
                    title = playlist.title,
                    mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST,
                    artworkUrl = playlist.imageUrl
                )
            }
            ImmutableList.copyOf(tracks + albums + playlists)
        }.getOrElse { ImmutableList.of() }
    }
}
