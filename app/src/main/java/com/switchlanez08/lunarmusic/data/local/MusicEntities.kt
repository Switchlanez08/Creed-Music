package com.switchlanez08.lunarmusic

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "albums",
    indices = [
        Index(value = ["artistId"]),
        Index(value = ["artistName"]),
        Index(value = ["isFavorite"]),
        Index(value = ["isEssential"]),
        Index(value = ["productionYear"])
    ]
)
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
    val isEssential: Boolean = false,
    val description: String,
    val imageUrl: String?,
    val releaseDateText: String?,
    val summaryText: String,
    val labelText: String?,
    val dateCreatedEpoch: Long = 0L,
    val productionYear: Int = 0,
    val premiereDateEpoch: Long = 0L,
    val genresText: String = "",
    val tagsText: String = "",
    val releaseCategory: String = "ALBUM"
)

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["albumId"]),
        Index(value = ["artist"]),
        Index(value = ["isFavorite"])
    ]
)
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
    val isFavorite: Boolean,
    val isPopular: Boolean = false,
    val year: Int = 0,
    val premiereDateEpoch: Long = 0L,
    val dateCreatedEpoch: Long = 0L,
    val lastPlayedEpoch: Long = 0L,
    val playCount: Int = 0,
    val durationTicks: Long = 0L,
    val genresText: String = "",
    val tagsText: String = ""
)

@Entity(
    tableName = "artists",
    indices = [
        Index(value = ["name"]),
        Index(value = ["isFavorite"])
    ]
)
data class ArtistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val imageUrl: String?,
    val heroImageUrl: String? = null,
    val logoImageUrl: String? = null,
    val bio: String = "",
    val genresText: String = "",
    val originLocation: String? = null,
    val birthDateText: String? = null,
    val isFavorite: Boolean = false
)

@Entity(
    tableName = "playlists",
    indices = [
        Index(value = ["title"]),
        Index(value = ["isFavorite"])
    ]
)
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val title: String,
    val songCount: Int,
    val imageUrl: String?,
    val isFavorite: Boolean = false,
    val overview: String = "",
    val tagsText: String = "",
    val lastUpdatedEpoch: Long = 0L
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "position"],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["trackId"])
    ]
)
data class PlaylistTrackEntity(
    val playlistId: String,
    val position: Int,
    val trackId: String
)
