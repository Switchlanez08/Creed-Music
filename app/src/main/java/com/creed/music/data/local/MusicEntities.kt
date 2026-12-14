package com.creed.music

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artistName: String,
    val artistId: String?,
    val genreAndYear: String,
    val isLossless: Boolean,
    val losslessLabel: String?,
    val isExplicit: Boolean,
    val isFavorite: Boolean,
    val description: String,
    val imageUrl: String?,
    val releaseDateText: String?,
    val summaryText: String,
    val labelText: String?,
    val dateCreatedEpoch: Long = 0L
)

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val albumId: String,
    val albumTitle: String,
    val discNumber: Int,
    val trackNumber: Int,
    val title: String,
    val artist: String,
    val imageUrl: String?,
    val isLossless: Boolean,
    val losslessLabel: String?,
    val isExplicit: Boolean,
    val isFavorite: Boolean
)

@Entity(tableName = "artists")
data class ArtistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val imageUrl: String?
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val title: String,
    val songCount: Int,
    val imageUrl: String?
)
