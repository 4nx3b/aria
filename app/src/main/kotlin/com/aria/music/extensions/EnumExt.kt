package com.aria.music.extensions

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata as Media3Metadata
import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.resize
import com.music.innertube.models.SongItem
import java.util.Locale

inline fun <reified T : Enum<T>> String?.toEnum(defaultValue: T): T =
    if (this == null) defaultValue
    else runCatching { enumValueOf<T>(this) }.getOrDefault(defaultValue)

fun Long.formatDuration(): String {
    if (this <= 0L) return "0:00"
    val totalSeconds = this / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun Int.formatDurationSeconds(): String = (this.toLong() * 1000L).formatDuration()

fun String?.highResThumbnail(size: Int = 1080): String? =
    this?.resize(size, size)

fun SongItem.toAriaMetadata(): MediaMetadata = MediaMetadata(
    id = id,
    title = title,
    artists = artists.map { MediaMetadata.Artist(id = it.id, name = it.name) },
    duration = duration ?: 0,
    thumbnailUrl = thumbnail.highResThumbnail(544),
    album = album?.let { MediaMetadata.Album(id = it.id, title = it.name) },
    explicit = explicit,
    musicVideoType = null,
)

fun MediaMetadata.toMediaItem(): MediaItem {
    val artUri = thumbnailUrl?.highResThumbnail(544)?.toUri()
    val extras = android.os.Bundle().apply {
        putString("artists", artistText)
        putString("albumId", album?.id)
        putString("albumTitle", album?.title)
        putInt("durationSec", duration)
        putBoolean("explicit", explicit)
        if (!localUri.isNullOrBlank()) putString("localUri", localUri)
        if (replayGainDb != null) putDouble("replayGainDb", replayGainDb)
    }
    val targetUri = (localUri?.takeIf { it.isNotBlank() } ?: id).toUri()
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(targetUri) // Local content:// plays directly; YouTube IDs resolve via YTPlayerUtils
        .setCustomCacheKey(id)
        .setMediaMetadata(
            Media3Metadata.Builder()
                .setTitle(title)
                .setArtist(artistText)
                .setAlbumTitle(album?.title)
                .setArtworkUri(artUri)
                .setExtras(extras)
                .build(),
        )
        .build()
}

fun MediaItem.toAriaMetadata(): MediaMetadata {
    val extras = mediaMetadata.extras
    return MediaMetadata(
        id = mediaId,
        title = mediaMetadata.title?.toString().orEmpty(),
        artists = listOf(
            MediaMetadata.Artist(
                id = null,
                name = extras?.getString("artists") ?: mediaMetadata.artist?.toString().orEmpty(),
            ),
        ),
        duration = extras?.getInt("durationSec") ?: 0,
        thumbnailUrl = mediaMetadata.artworkUri?.toString(),
        album = extras?.getString("albumId")?.let { id ->
            MediaMetadata.Album(id = id, title = extras.getString("albumTitle").orEmpty())
        },
        explicit = extras?.getBoolean("explicit") ?: false,
        localUri = extras?.getString("localUri"),
        replayGainDb = extras?.takeIf { it.containsKey("replayGainDb") }?.getDouble("replayGainDb"),
    )
}
