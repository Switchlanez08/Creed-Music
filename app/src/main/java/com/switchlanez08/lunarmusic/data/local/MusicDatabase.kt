package com.switchlanez08.lunarmusic

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Query("SELECT * FROM albums ORDER BY title COLLATE NOCASE ASC")
    fun observeAllAlbums(): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums ORDER BY dateCreatedEpoch DESC LIMIT :limit")
    fun observeRecentAlbums(limit: Int = 6): Flow<List<AlbumEntity>>

    @Query("SELECT * FROM albums WHERE id = :albumId LIMIT 1")
    fun observeAlbumById(albumId: String): Flow<AlbumEntity?>

    @Query("UPDATE albums SET isFavorite = :isFavorite WHERE id = :albumId")
    suspend fun updateAlbumFavorite(albumId: String, isFavorite: Boolean)

    @Upsert
    suspend fun upsertAlbums(albums: List<AlbumEntity>)

    @Upsert
    suspend fun upsertAlbum(album: AlbumEntity)

    @Query("SELECT * FROM tracks WHERE albumId = :albumId ORDER BY discNumber ASC, trackNumber ASC")
    fun observeTracksForAlbum(albumId: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Upsert
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE ASC")
    fun observeAllArtists(): Flow<List<ArtistEntity>>

    @Upsert
    suspend fun upsertArtists(artists: List<ArtistEntity>)

    @Query("SELECT * FROM playlists ORDER BY title COLLATE NOCASE ASC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Upsert
    suspend fun upsertPlaylists(playlists: List<PlaylistEntity>)

    @Query("DELETE FROM artists WHERE id IN (:ids)")
    suspend fun deleteArtistsByIds(ids: List<String>)

    @Query("DELETE FROM albums WHERE id IN (:ids)")
    suspend fun deleteAlbumsByIds(ids: List<String>)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteTracksByIds(ids: List<String>)

    @Query("DELETE FROM playlists WHERE id IN (:ids)")
    suspend fun deletePlaylistsByIds(ids: List<String>)

    @Query("DELETE FROM playlists")
    suspend fun clearAllPlaylists()

    @Query("DELETE FROM artists")
    suspend fun clearAllArtists()

    @Query("DELETE FROM albums")
    suspend fun clearAllAlbums()

    @Query("DELETE FROM tracks")
    suspend fun clearAllTracks()

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistTrackLinksOnce(playlistId: String): List<PlaylistTrackEntity>

    @Upsert
    suspend fun upsertPlaylistTracks(links: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deletePlaylistTracksForPlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks")
    suspend fun clearAllPlaylistTracks()

    @Query("UPDATE artists SET isFavorite = :isFavorite WHERE id = :artistId")
    suspend fun updateArtistFavorite(artistId: String, isFavorite: Boolean)

    @Query("UPDATE playlists SET isFavorite = :isFavorite WHERE id = :playlistId")
    suspend fun updatePlaylistFavorite(playlistId: String, isFavorite: Boolean)

    @Query("UPDATE tracks SET isFavorite = :isFavorite WHERE id = :trackId")
    suspend fun updateTrackFavorite(trackId: String, isFavorite: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedEpoch = :playedAtEpoch WHERE id = :trackId")
    suspend fun recordTrackPlayedLocal(trackId: String, playedAtEpoch: Long)

    @Query("""
        SELECT * FROM albums 
        WHERE title LIKE '%' || :query || '%' 
           OR artistName LIKE '%' || :query || '%'
        ORDER BY title COLLATE NOCASE ASC LIMIT 30
    """)
    suspend fun searchAlbumsLocal(query: String): List<AlbumEntity>

    @Query("SELECT * FROM albums ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllAlbumsOnce(): List<AlbumEntity>

    @Query("SELECT * FROM albums ORDER BY dateCreatedEpoch DESC LIMIT :limit")
    suspend fun getRecentAlbumsOnce(limit: Int = 20): List<AlbumEntity>

    @Query("SELECT * FROM albums WHERE id = :albumId LIMIT 1")
    suspend fun getAlbumByIdOnce(albumId: String): AlbumEntity?

    @Query("SELECT * FROM tracks WHERE albumId = :albumId ORDER BY discNumber ASC, trackNumber ASC")
    suspend fun getTracksForAlbumOnce(albumId: String): List<TrackEntity>

    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllArtistsOnce(): List<ArtistEntity>

    @Query("SELECT * FROM playlists ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query("""
        SELECT * FROM tracks 
        WHERE title LIKE '%' || :query || '%' 
           OR artist LIKE '%' || :query || '%'
           OR albumTitle LIKE '%' || :query || '%'
        ORDER BY title COLLATE NOCASE ASC LIMIT 40
    """)
    suspend fun searchTracksLocal(query: String): List<TrackEntity>

    @Query("""
        SELECT * FROM artists 
        WHERE name LIKE '%' || :query || '%'
        ORDER BY name COLLATE NOCASE ASC LIMIT 15
    """)
    suspend fun searchArtistsLocal(query: String): List<ArtistEntity>

    @Query("""
        SELECT * FROM playlists 
        WHERE title LIKE '%' || :query || '%'
        ORDER BY title COLLATE NOCASE ASC LIMIT 25
    """)
    suspend fun searchPlaylistsLocal(query: String): List<PlaylistEntity>

    @Query("""
        SELECT * FROM albums 
        WHERE artistName LIKE '%' || :artistName || '%'
        ORDER BY title COLLATE NOCASE ASC
    """)
    suspend fun getAlbumsByArtistLocal(artistName: String): List<AlbumEntity>

    @Query("""
        SELECT * FROM tracks 
        WHERE artist LIKE '%' || :artistName || '%'
        ORDER BY title COLLATE NOCASE ASC
    """)
    suspend fun getTracksByArtistLocal(artistName: String): List<TrackEntity>

}

@Database(
    entities = [
        AlbumEntity::class,
        TrackEntity::class,
        ArtistEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var INSTANCE: MusicDatabase? = null

        fun getInstance(context: Context): MusicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MusicDatabase::class.java,
                    "jellyfin_music_cache.db"
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build().also { INSTANCE = it }
            }
        }
    }
}
