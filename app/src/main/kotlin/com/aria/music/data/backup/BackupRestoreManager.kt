package com.aria.music.data.backup

import android.content.Context
import android.net.Uri
import com.aria.music.data.db.AriaDao
import com.aria.music.data.db.FollowedArtistEntity
import com.aria.music.data.db.PinnedItemEntity
import com.aria.music.data.db.PlaylistEntity
import com.aria.music.data.db.PlaylistSongCrossRef
import com.aria.music.data.db.SavedAlbumEntity
import com.aria.music.data.db.SearchHistoryEntity
import com.aria.music.data.db.SongEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Versioned JSON backup & restore of Aria's local library via Android SAF.
 * Never exports YouTube cookies or sensitive credentials.
 */
@Singleton
class BackupRestoreManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: AriaDao,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun buildBackupJson(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val liked = dao.observeLikedSongs().first()
            val playlistsWithCount = dao.observePlaylists().first()
            val exportedPlaylists = playlistsWithCount.map { pw ->
                val tracks = dao.observePlaylistSongs(pw.playlist.id).first()
                BackupPlaylist(
                    id = pw.playlist.id,
                    name = pw.playlist.name,
                    description = pw.playlist.description,
                    thumbnailUrl = pw.playlist.thumbnailUrl,
                    tracks = tracks.map { it.toBackupSong() },
                )
            }
            val albums = dao.observeSavedAlbums().first().map {
                BackupAlbum(it.id, it.title, it.artistName, it.artistId, it.year, it.thumbnailUrl)
            }
            val artists = dao.observeFollowedArtists().first().map {
                BackupArtist(it.id, it.name, it.thumbnailUrl)
            }
            val pins = dao.observePinnedItems().first().map {
                BackupPin(it.id, it.type, it.title, it.subtitle, it.thumbnailUrl)
            }
            val searches = dao.observeSearchHistory().first().map { it.query }

            val snapshot = AriaBackup(
                schemaVersion = 1,
                exportedAtMs = System.currentTimeMillis(),
                likedSongs = liked.map { it.toBackupSong() },
                playlists = exportedPlaylists,
                savedAlbums = albums,
                followedArtists = artists,
                pinnedItems = pins,
                searchHistory = searches,
            )
            json.encodeToString(snapshot)
        }
    }

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildBackupJson().getOrThrow()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
            } ?: error("Could not open output stream")
            val decoded = json.decodeFromString<AriaBackup>(payload)
            decoded.likedSongs.size + decoded.playlists.size + decoded.savedAlbums.size + decoded.followedArtists.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use {
                it.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Could not read backup file")
            importFromJson(raw).getOrThrow()
        }
    }

    suspend fun importFromJson(raw: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val backup = json.decodeFromString<AriaBackup>(raw)
            var count = 0

            backup.likedSongs.forEach { s ->
                dao.insertSongIgnore(s.toEntity(liked = true, likedAt = System.currentTimeMillis()))
                dao.setLiked(s.id, true, System.currentTimeMillis())
                count++
            }
            backup.playlists.forEach { pl ->
                dao.upsertPlaylist(
                    PlaylistEntity(
                        id = pl.id,
                        name = pl.name,
                        description = pl.description,
                        thumbnailUrl = pl.thumbnailUrl,
                    ),
                )
                pl.tracks.forEachIndexed { idx, track ->
                    dao.insertSongIgnore(track.toEntity(liked = false, likedAt = null))
                    dao.insertPlaylistSong(PlaylistSongCrossRef(pl.id, track.id, idx))
                }
                count++
            }
            backup.savedAlbums.forEach { a ->
                dao.saveAlbum(SavedAlbumEntity(a.id, a.title, a.artistName, a.artistId, a.year, a.thumbnailUrl))
                count++
            }
            backup.followedArtists.forEach { a ->
                dao.followArtist(FollowedArtistEntity(a.id, a.name, a.thumbnailUrl))
                count++
            }
            backup.pinnedItems.forEach { p ->
                dao.pinItem(PinnedItemEntity(p.id, p.type, p.title, p.subtitle, p.thumbnailUrl))
            }
            backup.searchHistory.reversed().forEach { q ->
                dao.saveSearchQuery(SearchHistoryEntity(q))
            }
            count
        }
    }
}

@Serializable
private data class AriaBackup(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = 0L,
    val likedSongs: List<BackupSong> = emptyList(),
    val playlists: List<BackupPlaylist> = emptyList(),
    val savedAlbums: List<BackupAlbum> = emptyList(),
    val followedArtists: List<BackupArtist> = emptyList(),
    val pinnedItems: List<BackupPin> = emptyList(),
    val searchHistory: List<String> = emptyList(),
)

@Serializable
private data class BackupSong(
    val id: String,
    val title: String,
    val artists: String,
    val primaryArtistId: String? = null,
    val albumId: String? = null,
    val albumTitle: String? = null,
    val durationSec: Int = 0,
    val thumbnailUrl: String? = null,
    val explicit: Boolean = false,
) {
    fun toEntity(liked: Boolean, likedAt: Long?) = SongEntity(
        id = id,
        title = title,
        artistsJson = artists,
        primaryArtistId = primaryArtistId,
        albumId = albumId,
        albumTitle = albumTitle,
        durationSec = durationSec,
        thumbnailUrl = thumbnailUrl,
        explicit = explicit,
        liked = liked,
        likedAt = likedAt,
    )
}

private fun SongEntity.toBackupSong() = BackupSong(
    id = id,
    title = title,
    artists = artistsJson,
    primaryArtistId = primaryArtistId,
    albumId = albumId,
    albumTitle = albumTitle,
    durationSec = durationSec,
    thumbnailUrl = thumbnailUrl,
    explicit = explicit,
)

@Serializable
private data class BackupPlaylist(
    val id: String,
    val name: String,
    val description: String = "",
    val thumbnailUrl: String? = null,
    val tracks: List<BackupSong> = emptyList(),
)

@Serializable
private data class BackupAlbum(
    val id: String,
    val title: String,
    val artistName: String,
    val artistId: String? = null,
    val year: Int? = null,
    val thumbnailUrl: String? = null,
)

@Serializable
private data class BackupArtist(
    val id: String,
    val name: String,
    val thumbnailUrl: String? = null,
)

@Serializable
private data class BackupPin(
    val id: String,
    val type: String,
    val title: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
)
