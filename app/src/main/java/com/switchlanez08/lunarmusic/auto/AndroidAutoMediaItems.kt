@file:Suppress("PackageDirectoryMismatch")

package com.switchlanez08.lunarmusic

import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants

internal object AndroidAutoMediaItems {
    const val ROOT_ID = "auto_root"
    const val TAB_RECENT = "auto_tab_recent"
    const val TAB_ALBUMS = "auto_tab_albums"
    const val TAB_PLAYLISTS = "auto_tab_playlists"
    const val TAB_DOWNLOADS = "auto_tab_downloads"
    const val SECTION_ARTISTS = "auto_section_artists"
    const val SECTION_ALBUMS = "auto_section_albums"
    const val SECTION_SONGS = "auto_section_songs"
    const val SECTION_DL_ARTISTS = "auto_section_dl_artists"
    const val SECTION_DL_ALBUMS = "auto_section_dl_albums"
    const val SECTION_DL_PLAYLISTS = "auto_section_dl_playlists"
    const val SECTION_DL_SONGS = "auto_section_dl_songs"
    const val SECTION_RADIOS = "auto_section_radios"
    const val SECTION_MOODS = "auto_section_moods"
    const val MIX_TRACK = "auto_mix_track"
    const val MIX_ALBUM = "auto_mix_album"
    const val PREFIX_ALBUM = "auto_album:"
    const val PREFIX_DL_ALBUM = "auto_dl_album:"
    const val PREFIX_DL_ARTIST = "auto_dl_artist:"
    const val PREFIX_DL_PLAYLIST = "auto_dl_playlist:"
    const val PREFIX_ARTIST = "auto_artist:"
    const val PREFIX_PLAYLIST = "auto_playlist:"
    const val PREFIX_MOOD = "auto_mood:"
    const val PREFIX_TRACK = "auto_track:"
    const val PREFIX_SHUFFLE = "auto_shuffle:"
    const val IN_LIST = "|in="

    fun trackId(mediaId: String): String =
        mediaId.removePrefix(PREFIX_TRACK).substringBefore(IN_LIST)

    fun gradientCoverUri(
        context: android.content.Context,
        fileName: String,
        label: String,
        colors: IntArray
    ): Uri? = runCatching {
        val file = java.io.File(context.cacheDir, "v5_$fileName")
        if (!file.exists()) {
            val size = 512
            val bmp = android.graphics.Bitmap.createBitmap(
                size,
                size,
                android.graphics.Bitmap.Config.ARGB_8888
            )
            val canvas = android.graphics.Canvas(bmp)
            val bgPaint = android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG
            ).apply {
                shader = android.graphics.LinearGradient(
                    0f,
                    0f,
                    size.toFloat(),
                    size.toFloat(),
                    colors,
                    null,
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

            val textPaint = android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG or
                        android.graphics.Paint.SUBPIXEL_TEXT_FLAG or
                        android.graphics.Paint.FILTER_BITMAP_FLAG
            ).apply {
                color = android.graphics.Color.WHITE
                textSize = 78f
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.create(
                    android.graphics.Typeface.DEFAULT,
                    android.graphics.Typeface.BOLD
                )
            }
            val lines = label.split(" ")
            val lineHeight = textPaint.fontSpacing
            val startY = (size / 2f) - ((lines.size - 1) * lineHeight / 2f) -
                    ((textPaint.descent() + textPaint.ascent()) / 2f)
            lines.forEachIndexed { index, line ->
                canvas.drawText(line, size / 2f, startY + index * lineHeight, textPaint)
            }

            file.outputStream().use { out ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out)
            }
            bmp.recycle()
        }
        androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        ).also { uri ->
            listOf(
                "com.google.android.projection.gearhead",
                "com.google.android.gms",
                "com.google.android.autosimulator"
            ).forEach { pkg ->
                runCatching {
                    context.grantUriPermission(
                        pkg,
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
        }
    }.getOrNull()

    fun shuffleItem(parentId: String): MediaItem = MediaItem.Builder()
        .setMediaId("$PREFIX_SHUFFLE$parentId")
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle("Shuffle")
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build()
        )
        .build()

    fun rootItem(): MediaItem = browsableItem(
        mediaId = ROOT_ID,
        title = "Lunar Music",
        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
    )

    @OptIn(UnstableApi::class)
    fun browsableItem(
        mediaId: String,
        title: String,
        mediaType: Int,
        subtitle: String? = null,
        artworkUrl: String? = null,
        groupTitle: String? = null,
        childBrowsableStyle: Int? = null,
        childPlayableStyle: Int? = null
    ): MediaItem {
        val extras = Bundle().apply {
            if (!groupTitle.isNullOrBlank()) {
                putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, groupTitle)
            }
            if (childBrowsableStyle != null) {
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, childBrowsableStyle)
            }
            if (childPlayableStyle != null) {
                putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, childPlayableStyle)
            }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(subtitle)
            .setMediaType(mediaType)
            .setArtworkUri(artworkUrl?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(metadata)
            .build()
    }

    @OptIn(UnstableApi::class)
    fun playableItem(
        id: String,
        title: String,
        artist: String,
        album: String,
        artworkUrl: String?,
        groupTitle: String? = null
    ): MediaItem {
        val extras = Bundle().apply {
            if (!groupTitle.isNullOrBlank()) {
                putString(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_GROUP_TITLE, groupTitle)
            }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .setArtworkUri(artworkUrl?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId("$PREFIX_TRACK$id")
            .setMediaMetadata(metadata)
            .build()
    }
}
