package com.aria.music.playback

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.core.content.getSystemService
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.aria.music.constants.AudioQuality
import com.aria.music.data.db.AriaDao
import com.aria.music.data.db.SongEntity
import com.aria.music.models.MediaMetadata
import com.aria.music.youtube.AppProxy
import com.aria.music.youtube.YTPlayerUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads resolved YouTube Music streams straight into Media3 SimpleCache
 * so tracks play completely offline with zero duplicate storage.
 */
@UnstableApi
@Singleton
class OfflineCacheManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val playerCache: SimpleCache,
    private val dao: AriaDao,
    private val stateBus: PlaybackStateBus,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager: ConnectivityManager? = context.getSystemService()

    private val _activeDownloads = MutableStateFlow<Map<String, Float>>(emptyMap())
    val activeDownloads: StateFlow<Map<String, Float>> = _activeDownloads.asStateFlow()

    fun cacheTrack(track: MediaMetadata, audioQuality: AudioQuality = AudioQuality.HIGH) {
        if (track.id in _activeDownloads.value) return
        scope.launch { cacheTrackSync(track, audioQuality) }
    }

    suspend fun cacheTrackSync(track: MediaMetadata, audioQuality: AudioQuality = AudioQuality.HIGH) {
        if (track.id in _activeDownloads.value) return
        val cm = connectivityManager ?: return
        _activeDownloads.update { it + (track.id to 0f) }
        try {
            dao.insertSongIgnore(SongEntity.fromMetadata(track))
            val playbackData = YTPlayerUtils.playerResponseForPlayback(
                videoId = track.id,
                audioQuality = audioQuality,
                connectivityManager = cm,
            ).getOrThrow()

            val okHttp = OkHttpDataSource.Factory(AppProxy.sharedClient)
                .setDefaultRequestProperties(playbackData.streamHeaders)
            val upstream = DefaultDataSource.Factory(context, okHttp).createDataSource()
            val sinkFactory = CacheDataSink.Factory()
                .setCache(playerCache)
                .setFragmentSize(5L * 1024L * 1024L)
            val cacheDs = CacheDataSource(
                playerCache,
                upstream,
                androidx.media3.datasource.FileDataSource(),
                sinkFactory.createDataSink(),
                CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR,
                null,
            )
            val dataSpec = DataSpec.Builder()
                .setUri(Uri.parse(playbackData.streamUrl))
                .setKey(track.id)
                .build()
            val writer = CacheWriter(
                cacheDs,
                dataSpec,
                null,
            ) { requestLength, bytesCached, _ ->
                if (requestLength > 0L) {
                    val frac = (bytesCached.toFloat() / requestLength.toFloat()).coerceIn(0f, 1f)
                    _activeDownloads.update { it + (track.id to frac) }
                }
            }
            writer.cache()
            stateBus.markCached(track.id)
        } catch (e: Exception) {
            Timber.w(e, "Offline cache failed for ${track.id}")
            stateBus.postError("Offline save failed: ${e.message ?: "error"}")
        } finally {
            _activeDownloads.update { it - track.id }
        }
    }

    fun removeCachedTrack(videoId: String) {
        scope.launch {
            runCatching { playerCache.removeResource(videoId) }
            stateBus.updateCachedIds(stateBus.cachedTrackIds.value - videoId)
        }
    }
}
