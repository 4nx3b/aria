package com.aria.music.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.aria.music.models.MediaMetadata

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artistsJson: String, // display string or JSON; we store comma-separated names + primary artist id
    val primaryArtistId: String? = null,
    val albumId: String? = null,
    val albumTitle: String? = null,
    val durationSec: Int = 0,
    val thumbnailUrl: String? = null,
    val explicit: Boolean = false,
    val liked: Boolean = false,
    val likedAt: Long? = null,
    val playCount: Int = 0,
    val totalPlayMs: Long = 0L,
    val lastPlayedAt: Long? = null,
    val addedAt: Long = System.currentTimeMillis(),
) {
    fun toMediaMetadata(): MediaMetadata = MediaMetadata(
        id = id,
        title = title,
        artists = artistsJson.split(", ").filter { it.isNotBlank() }.mapIndexed { index, name ->
            MediaMetadata.Artist(id = if (index == 0) primaryArtistId else null, name = name)
        }.ifEmpty { listOf(MediaMetadata.Artist(primaryArtistId, "Unknown Artist")) },
        duration = durationSec,
        thumbnailUrl = thumbnailUrl,
        album = albumId?.let { MediaMetadata.Album(it, albumTitle.orEmpty()) },
        explicit = explicit,
    )

    companion object {
        fun fromMetadata(meta: MediaMetadata, liked: Boolean = false, likedAt: Long? = null) = SongEntity(
            id = meta.id,
            title = meta.title,
            artistsJson = meta.artistText,
            primaryArtistId = meta.primaryArtistId,
            albumId = meta.album?.id,
            albumTitle = meta.album?.title,
            durationSec = meta.duration,
            thumbnailUrl = meta.thumbnailUrl,
            explicit = meta.explicit,
            liked = liked,
            likedAt = likedAt,
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val thumbnailUrl: String? = null,
    val isRemote: Boolean = false,
    val tag: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("songId")],
)
data class PlaylistSongCrossRef(
    val playlistId: String,
    val songId: String,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis(),
)

data class PlaylistWithCount(
    @Embedded val playlist: PlaylistEntity,
    @ColumnInfo(name = "songCount") val songCount: Int,
)

@Entity(tableName = "saved_albums")
data class SavedAlbumEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artistName: String,
    val artistId: String? = null,
    val year: Int? = null,
    val thumbnailUrl: String? = null,
    val savedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "followed_artists")
data class FollowedArtistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val thumbnailUrl: String? = null,
    val followedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "play_events",
    indices = [Index("songId"), Index("timestampMs")],
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: String,
    val title: String,
    val artistName: String,
    val artistId: String? = null,
    val albumId: String? = null,
    val albumTitle: String? = null,
    val thumbnailUrl: String? = null,
    val durationPlayedMs: Long,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "pinned_items")
data class PinnedItemEntity(
    @PrimaryKey val id: String,
    val type: String, // "album", "playlist", "artist", "song"
    val title: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
    val pinnedAt: Long = System.currentTimeMillis(),
)

data class TopTrackStat(
    val songId: String,
    val title: String,
    val artistName: String,
    val thumbnailUrl: String?,
    val playCount: Int,
    val totalMs: Long,
)

data class TopArtistStat(
    val artistName: String,
    val artistId: String?,
    val thumbnailUrl: String?,
    val playCount: Int,
    val totalMs: Long,
)

data class DailyListeningStat(
    val dayKey: Long, // epoch day
    val totalMs: Long,
)
