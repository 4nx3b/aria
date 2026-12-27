package com.aria.music.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.aria.music.extensions.toAriaMetadata
import com.aria.music.extensions.toMediaItem
import com.aria.music.models.MediaMetadata
import com.aria.music.models.StreamStats
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UI-facing singleton wrapping Media3 MediaController so every screen in Aria
 * shares instant, lifecycle-safe playback state and controls.
 */
@UnstableApi
@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stateBus: PlaybackStateBus,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null

    private val _currentTrack = MutableStateFlow<MediaMetadata?>(null)
    val currentTrack: StateFlow<MediaMetadata?> = _currentTrack.asStateFlow()

    private val _queue = MutableStateFlow<List<MediaMetadata>>(emptyList())
    val queue: StateFlow<List<MediaMetadata>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _playbackPitch = MutableStateFlow(1.0f)
    val playbackPitch: StateFlow<Float> = _playbackPitch.asStateFlow()

    private val _loopStartMs = MutableStateFlow<Long?>(null)
    val loopStartMs: StateFlow<Long?> = _loopStartMs.asStateFlow()

    private val _loopEndMs = MutableStateFlow<Long?>(null)
    val loopEndMs: StateFlow<Long?> = _loopEndMs.asStateFlow()

    val currentStreamStats: StateFlow<StreamStats?> = stateBus.currentStreamStats
    val sleepTimerRemainingMs: StateFlow<Long?> = stateBus.sleepTimerRemainingMs
    val sleepAfterCurrentTrack: StateFlow<Boolean> = stateBus.sleepAfterCurrentTrack
    val lastError: StateFlow<String?> = stateBus.lastError
    val infoMessage: StateFlow<String?> = stateBus.infoMessage
    val cachedTrackIds: StateFlow<Set<String>> = stateBus.cachedTrackIds

    init {
        connect()
        scope.launch {
            while (true) {
                val c = controller
                if (c != null) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    _positionMs.value = pos
                    if (c.duration > 0L) _durationMs.value = c.duration
                    // Enforce A-B section loop smoothly when both markers are set
                    val a = _loopStartMs.value
                    val b = _loopEndMs.value
                    if (a != null && b != null && b > a + 500L && pos >= b && c.isPlaying) {
                        c.seekTo(a)
                    }
                }
                delay(if (_isPlaying.value) 150L else 500L)
            }
        }
    }

    private fun connect() {
        val token = SessionToken(context, ComponentName(context, MusicService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }.getOrNull()?.let { mc ->
                    controller = mc
                    mc.addListener(object : Player.Listener {
                        override fun onEvents(player: Player, events: Player.Events) {
                            syncFrom(player)
                        }
                    })
                    syncFrom(mc)
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun syncFrom(player: Player) {
        val prevId = _currentTrack.value?.id
        val items = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).toAriaMetadata() }
        _queue.value = items
        _currentIndex.value = player.currentMediaItemIndex.coerceAtLeast(0)
        val nextTrack = player.currentMediaItem?.toAriaMetadata()
        if (nextTrack?.id != prevId) {
            _loopStartMs.value = null
            _loopEndMs.value = null
        }
        _currentTrack.value = nextTrack
        _isPlaying.value = player.isPlaying
        _isBuffering.value = player.playbackState == Player.STATE_BUFFERING
        _durationMs.value = player.duration.coerceAtLeast(0L)
        _positionMs.value = player.currentPosition.coerceAtLeast(0L)
        _shuffleEnabled.value = player.shuffleModeEnabled
        _repeatMode.value = player.repeatMode
        _playbackSpeed.value = player.playbackParameters.speed
        _playbackPitch.value = player.playbackParameters.pitch
        stateBus.setActiveVideo(player.currentMediaItem?.mediaId)
    }

    fun playTracks(tracks: List<MediaMetadata>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val c = controller ?: return
        stateBus.postError(null)
        c.shuffleModeEnabled = shuffle
        c.setMediaItems(tracks.map { it.toMediaItem() }, startIndex.coerceIn(0, tracks.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun playSingle(track: MediaMetadata) = playTracks(listOf(track), 0)

    fun playNext(track: MediaMetadata) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playSingle(track)
            return
        }
        val insertAt = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
        c.addMediaItem(insertAt, track.toMediaItem())
    }

    fun addToQueue(track: MediaMetadata) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playSingle(track)
            return
        }
        c.addMediaItem(track.toMediaItem())
    }

    fun playNextTracks(tracks: List<MediaMetadata>) {
        if (tracks.isEmpty()) return
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playTracks(tracks, 0)
            return
        }
        val insertAt = (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount)
        c.addMediaItems(insertAt, tracks.map { it.toMediaItem() })
    }

    fun addTracksToQueue(tracks: List<MediaMetadata>) {
        if (tracks.isEmpty()) return
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playTracks(tracks, 0)
            return
        }
        c.addMediaItems(tracks.map { it.toMediaItem() })
    }

    fun moveQueueItem(from: Int, to: Int) {
        val c = controller ?: return
        if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) {
            c.moveMediaItem(from, to)
        }
    }

    fun removeQueueItem(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            c.removeMediaItem(index)
        }
    }

    fun clearQueue() {
        val c = controller ?: return
        c.clearMediaItems()
        _currentTrack.value = null
    }

    fun skipToQueueIndex(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            c.seekToDefaultPosition(index)
            c.play()
        }
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE && c.mediaItemCount > 0) c.prepare()
            c.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val c = controller ?: return
        c.seekTo(positionMs.coerceAtLeast(0L))
        _positionMs.value = positionMs.coerceAtLeast(0L)
    }

    fun skipNext() {
        val c = controller ?: return
        if (c.hasNextMediaItem()) c.seekToNextMediaItem()
        c.play()
    }

    fun skipPrevious() {
        val c = controller ?: return
        if (c.currentPosition > 3_500L) {
            c.seekTo(0L)
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
        }
        c.play()
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setPlaybackParameters(speed: Float, pitch: Float = _playbackPitch.value) {
        val c = controller ?: return
        val s = speed.coerceIn(0.5f, 2.0f)
        val p = pitch.coerceIn(0.5f, 2.0f)
        c.setPlaybackParameters(androidx.media3.common.PlaybackParameters(s, p))
        _playbackSpeed.value = s
        _playbackPitch.value = p
    }

    fun setSleepTimerMinutes(minutes: Int) {
        val c = controller ?: return
        val args = Bundle().apply { putLong("duration_ms", minutes * 60_000L) }
        c.sendCustomCommand(SessionCommand(MusicService.CMD_SET_SLEEP_TIMER, Bundle.EMPTY), args)
    }

    fun sleepAfterTrack() {
        controller?.sendCustomCommand(SessionCommand(MusicService.CMD_SLEEP_END_OF_TRACK, Bundle.EMPTY), Bundle.EMPTY)
    }

    fun cancelSleepTimer() {
        controller?.sendCustomCommand(SessionCommand(MusicService.CMD_CANCEL_SLEEP_TIMER, Bundle.EMPTY), Bundle.EMPTY)
    }

    fun clearError() {
        stateBus.postError(null)
    }

    fun clearInfo() {
        stateBus.postInfo(null)
    }

    fun setLoopPointA() {
        val pos = _positionMs.value
        _loopStartMs.value = pos
        val end = _loopEndMs.value
        if (end != null && end <= pos + 500L) _loopEndMs.value = null
    }

    fun setLoopPointB() {
        val start = _loopStartMs.value ?: 0L
        val pos = _positionMs.value
        if (pos > start + 500L) {
            if (_loopStartMs.value == null) _loopStartMs.value = 0L
            _loopEndMs.value = pos
        }
    }

    fun clearLoop() {
        _loopStartMs.value = null
        _loopEndMs.value = null
    }
}
