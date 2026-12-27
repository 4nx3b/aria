package com.aria.music.playback

import com.aria.music.models.StreamStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight bridge between MusicService and UI/PlayerController for metadata
 * that Media3 MediaSession does not carry natively (codec/client diagnostics,
 * loudness normalization dB, sleep timer countdown, and playback errors).
 */
@Singleton
class PlaybackStateBus @Inject constructor() {
    data class ResolvedSource(val url: String, val headers: Map<String, String>)

    private val statsByVideoId = ConcurrentHashMap<String, StreamStats>()
    private val resolvedSources = ConcurrentHashMap<String, ResolvedSource>()

    private val _currentStreamStats = MutableStateFlow<StreamStats?>(null)
    val currentStreamStats: StateFlow<StreamStats?> = _currentStreamStats.asStateFlow()

    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

    private val _sleepAfterCurrentTrack = MutableStateFlow(false)
    val sleepAfterCurrentTrack: StateFlow<Boolean> = _sleepAfterCurrentTrack.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _infoMessage = MutableStateFlow<String?>(null)
    val infoMessage: StateFlow<String?> = _infoMessage.asStateFlow()

    private val _cachedTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val cachedTrackIds: StateFlow<Set<String>> = _cachedTrackIds.asStateFlow()

    fun recordStreamStats(stats: StreamStats) {
        statsByVideoId[stats.videoId] = stats
        _currentStreamStats.value = stats
    }

    fun recordResolvedSource(videoId: String, url: String, headers: Map<String, String>) {
        resolvedSources[videoId] = ResolvedSource(url, headers)
    }

    fun getResolvedSource(videoId: String): ResolvedSource? = resolvedSources[videoId]

    fun setActiveVideo(videoId: String?) {
        _currentStreamStats.value = videoId?.let { statsByVideoId[it] }
    }

    fun getStats(videoId: String): StreamStats? = statsByVideoId[videoId]

    fun updateSleepTimer(remainingMs: Long?) {
        _sleepTimerRemainingMs.value = remainingMs
    }

    fun setSleepAfterCurrentTrack(enabled: Boolean) {
        _sleepAfterCurrentTrack.value = enabled
    }

    fun postError(message: String?) {
        _lastError.value = message
    }

    fun postInfo(message: String?) {
        _infoMessage.value = message
    }

    fun updateCachedIds(ids: Set<String>) {
        _cachedTrackIds.value = ids
    }

    fun markCached(videoId: String) {
        _cachedTrackIds.update { it + videoId }
    }
}
