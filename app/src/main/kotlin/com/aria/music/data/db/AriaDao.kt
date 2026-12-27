package com.aria.music.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AriaDao {
    // Songs
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongIgnore(song: SongEntity): Long

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun getSong(id: String): SongEntity?

    @Query("SELECT * FROM songs WHERE id = :id")
    fun observeSong(id: String): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE liked = 1 ORDER BY likedAt DESC")
    fun observeLikedSongs(): Flow<List<SongEntity>>

    @Query("SELECT liked FROM songs WHERE id = :id")
    fun observeIsLiked(id: String): Flow<Boolean?>

    @Query("UPDATE songs SET liked = :liked, likedAt = :likedAt WHERE id = :id")
    suspend fun setLiked(id: String, liked: Boolean, likedAt: Long?)

    @Query("UPDATE songs SET playCount = playCount + 1, totalPlayMs = totalPlayMs + :playedMs, lastPlayedAt = :now WHERE id = :id")
    suspend fun recordSongPlay(id: String, playedMs: Long, now: Long)

    @Query("SELECT * FROM songs WHERE lastPlayedAt IS NOT NULL ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 30): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY addedAt DESC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    // Playlists
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: String)

    @Query("UPDATE playlists SET name = :name, description = :description, updatedAt = :now WHERE id = :id")
    suspend fun updatePlaylistMeta(id: String, name: String, description: String, now: Long)

    @Query("UPDATE playlists SET tag = :tag, updatedAt = :now WHERE id = :id")
    suspend fun updatePlaylistTag(id: String, tag: String, now: Long)

    @Query(
        """
        SELECT p.*, COUNT(ps.songId) AS songCount
        FROM playlists p
        LEFT JOIN playlist_songs ps ON p.id = ps.playlistId
        GROUP BY p.id
        ORDER BY p.updatedAt DESC
        """,
    )
    fun observePlaylists(): Flow<List<PlaylistWithCount>>

    @Query(
        """
        SELECT s.* FROM songs s
        INNER JOIN playlist_songs ps ON s.id = ps.songId
        WHERE ps.playlistId = :playlistId
        ORDER BY ps.position ASC
        """,
    )
    fun observePlaylistSongs(playlistId: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    fun observePlaylist(playlistId: String): Flow<PlaylistEntity?>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun nextPlaylistPosition(playlistId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistSong(ref: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: String, songId: String)

    @Query("UPDATE playlists SET updatedAt = :now, thumbnailUrl = COALESCE(:thumb, thumbnailUrl) WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: String, now: Long, thumb: String? = null)

    @Transaction
    suspend fun addSongToPlaylist(playlistId: String, song: SongEntity) {
        insertSongIgnore(song)
        val pos = nextPlaylistPosition(playlistId)
        insertPlaylistSong(PlaylistSongCrossRef(playlistId, song.id, pos))
        touchPlaylist(playlistId, System.currentTimeMillis(), song.thumbnailUrl)
    }

    @Query("UPDATE playlist_songs SET position = :position WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun updatePlaylistSongPosition(playlistId: String, songId: String, position: Int)

    @Transaction
    suspend fun updatePlaylistOrder(playlistId: String, orderedSongIds: List<String>) {
        orderedSongIds.forEachIndexed { idx, songId ->
            updatePlaylistSongPosition(playlistId, songId, idx)
        }
        touchPlaylist(playlistId, System.currentTimeMillis())
    }

    // Albums & Artists
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAlbum(album: SavedAlbumEntity)

    @Query("DELETE FROM saved_albums WHERE id = :id")
    suspend fun removeSavedAlbum(id: String)

    @Query("SELECT EXISTS(SELECT 1 FROM saved_albums WHERE id = :id)")
    fun observeIsAlbumSaved(id: String): Flow<Boolean>

    @Query("SELECT * FROM saved_albums ORDER BY savedAt DESC")
    fun observeSavedAlbums(): Flow<List<SavedAlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun followArtist(artist: FollowedArtistEntity)

    @Query("DELETE FROM followed_artists WHERE id = :id")
    suspend fun unfollowArtist(id: String)

    @Query("SELECT EXISTS(SELECT 1 FROM followed_artists WHERE id = :id)")
    fun observeIsArtistFollowed(id: String): Flow<Boolean>

    @Query("SELECT * FROM followed_artists ORDER BY followedAt DESC")
    fun observeFollowedArtists(): Flow<List<FollowedArtistEntity>>

    // History & Stats
    @Insert
    suspend fun insertPlayEvent(event: PlayEventEntity)

    @Query("SELECT * FROM play_events ORDER BY timestampMs DESC LIMIT :limit")
    fun observeHistory(limit: Int = 200): Flow<List<PlayEventEntity>>

    @Query("DELETE FROM play_events")
    suspend fun clearHistory()

    @Query("SELECT COALESCE(SUM(durationPlayedMs), 0) FROM play_events WHERE timestampMs >= :sinceMs")
    fun observeTotalListeningMs(sinceMs: Long): Flow<Long>

    @Query("SELECT COUNT(*) FROM play_events WHERE timestampMs >= :sinceMs")
    fun observeTotalPlayCount(sinceMs: Long): Flow<Int>

    @Query("SELECT COUNT(DISTINCT artistName) FROM play_events WHERE timestampMs >= :sinceMs")
    fun observeUniqueArtistCount(sinceMs: Long): Flow<Int>

    @Query(
        """
        SELECT songId, title, artistName, thumbnailUrl, COUNT(*) AS playCount, SUM(durationPlayedMs) AS totalMs
        FROM play_events
        WHERE timestampMs >= :sinceMs
        GROUP BY songId
        ORDER BY totalMs DESC, playCount DESC
        LIMIT :limit
        """,
    )
    fun observeTopTracks(sinceMs: Long, limit: Int = 15): Flow<List<TopTrackStat>>

    @Query(
        """
        SELECT artistName, artistId, MAX(thumbnailUrl) AS thumbnailUrl, COUNT(*) AS playCount, SUM(durationPlayedMs) AS totalMs
        FROM play_events
        WHERE timestampMs >= :sinceMs
        GROUP BY artistName
        ORDER BY totalMs DESC, playCount DESC
        LIMIT :limit
        """,
    )
    fun observeTopArtists(sinceMs: Long, limit: Int = 15): Flow<List<TopArtistStat>>

    @Query(
        """
        SELECT (timestampMs / 86400000) AS dayKey, SUM(durationPlayedMs) AS totalMs
        FROM play_events
        WHERE timestampMs >= :sinceMs
        GROUP BY dayKey
        ORDER BY dayKey ASC
        """,
    )
    fun observeDailyStats(sinceMs: Long): Flow<List<DailyListeningStat>>

    // Search history
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSearchQuery(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteSearchQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    @Query("SELECT * FROM search_history ORDER BY timestampMs DESC LIMIT 15")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    // Pinned shortcuts (Mornye feature)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun pinItem(item: PinnedItemEntity)

    @Query("DELETE FROM pinned_items WHERE id = :id")
    suspend fun unpinItem(id: String)

    @Query("SELECT EXISTS(SELECT 1 FROM pinned_items WHERE id = :id)")
    fun observeIsPinned(id: String): Flow<Boolean>

    @Query("SELECT * FROM pinned_items ORDER BY pinnedAt DESC")
    fun observePinnedItems(): Flow<List<PinnedItemEntity>>
}
