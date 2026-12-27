package com.aria.music.models

import androidx.compose.runtime.Immutable
import com.aria.music.constants.AppFont
import com.aria.music.constants.AudioQuality
import com.aria.music.constants.LyricsProviderId
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.constants.StreamBackend
import com.aria.music.constants.ThemeMode
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class MediaMetadata(
    val id: String,
    val title: String,
    val artists: List<Artist>,
    val duration: Int = 0, // seconds
    val thumbnailUrl: String? = null,
    val album: Album? = null,
    val explicit: Boolean = false,
    val localUri: String? = null,
    val musicVideoType: String? = null,
) {
    val artistText: String
        get() = artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }

    val primaryArtistId: String?
        get() = artists.firstOrNull { !it.id.isNullOrBlank() }?.id

    @Immutable
    @Serializable
    data class Artist(
        val id: String?,
        val name: String,
    )

    @Immutable
    @Serializable
    data class Album(
        val id: String,
        val title: String,
    )
}

@Immutable
data class StreamStats(
    val videoId: String,
    val itag: Int,
    val mimeType: String,
    val codec: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int?,
    val loudnessDb: Double?,
    val sourceClient: String,
    val backendName: String,
    val expiresInSeconds: Int,
    val contentLengthBytes: Long?,
) {
    val shortBadge: String
        get() = buildString {
            append(codec.uppercase())
            if (bitrateKbps > 0) append(" $bitrateKbps")
            if (sampleRateHz != null && sampleRateHz > 0) append(" · ${sampleRateHz / 1000}kHz")
        }
}

@Immutable
data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

@Immutable
data class LyricLine(
    val startMs: Long,
    val endMs: Long? = null,
    val text: String,
    val words: List<LyricWord> = emptyList(),
) {
    val isWordSynced: Boolean get() = words.isNotEmpty()
    val isInstrumental: Boolean get() = text.isBlank()
}

@Immutable
data class LyricsData(
    val lines: List<LyricLine>,
    val synced: Boolean,
    val wordSynced: Boolean,
    val provider: LyricsProviderId,
    val plainFallback: String? = null,
)

@Immutable
data class AccountProfile(
    val signedIn: Boolean = false,
    val name: String = "",
    val email: String = "",
    val channelHandle: String = "",
    val photoUrl: String = "",
)

@Immutable
data class EqualizerPreset(
    val id: String,
    val name: String,
    val levelsMillibels: List<Int>, // normalized 5-band offsets (-1500..1500 mB)
) {
    companion object {
        val defaults = listOf(
            EqualizerPreset("flat", "Flat", listOf(0, 0, 0, 0, 0)),
            EqualizerPreset("bass", "Bass Boost", listOf(700, 400, 0, -100, 100)),
            EqualizerPreset("vocal", "Vocal Clarity", listOf(-250, 150, 550, 450, 100)),
            EqualizerPreset("warm", "Warm Lounge", listOf(400, 300, 50, -150, -250)),
            EqualizerPreset("electronic", "Electronic", listOf(650, 250, -150, 350, 550)),
            EqualizerPreset("rock", "Rock", listOf(500, 200, -100, 300, 450)),
            EqualizerPreset("pop", "Pop", listOf(-100, 250, 500, 250, -100)),
            EqualizerPreset("jazz", "Jazz", listOf(350, 150, -150, 200, 400)),
            EqualizerPreset("late_night", "Late Night", listOf(250, 100, 200, -200, -350)),
        )
    }
}

@Immutable
data class AriaSettings(
    val audioQuality: AudioQuality = AudioQuality.AUTO,
    val streamBackend: StreamBackend = StreamBackend.INNERTUBEX,
    val dataSaver: Boolean = false,
    val audioNormalization: Boolean = true,
    val skipSilence: Boolean = false,
    val autoPlayRadio: Boolean = true,
    val persistentQueue: Boolean = true,
    val cacheMaxMb: Int = 1024,
    val reportPlaysToYouTube: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val appFont: AppFont = AppFont.GOOGLE_SANS_FLEX,
    val playerBackdropStyle: PlayerBackdropStyle = PlayerBackdropStyle.DYNAMIC_MESH,
    val swipeActionsEnabled: Boolean = true,
    val dynamicColor: Boolean = true,
    val seedColorArgb: Int = 0xFFFF5C8A.toInt(),
    val amoledDark: Boolean = false,
    val softerLight: Boolean = false,
    val floatingBlur: Boolean = true,
    val expressiveMotion: Boolean = true,
    val artworkPlayerTheme: Boolean = true,
    val lyricsProviderOrder: List<LyricsProviderId> = LyricsProviderId.entries,
    val disabledLyricsProviders: Set<LyricsProviderId> = emptySet(),
    val lyricsWordSweep: Boolean = true,
    val lyricsKeepScreenOn: Boolean = true,
    val lyricsFontScale: Float = 1.0f,
    val lyricsSyncOffsetMs: Long = 0L,
    val eqEnabled: Boolean = false,
    val eqPresetId: String = "flat",
    val eqBandLevels: List<Int> = listOf(0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val reverbStrength: Int = 0,
    val crossfadeSeconds: Int = 0,
    val sponsorBlockEnabled: Boolean = true,
    val spectrumVisualizerEnabled: Boolean = true,
)

@Immutable
data class LyricsSearchCandidate(
    val id: String,
    val trackName: String,
    val artistName: String,
    val albumName: String?,
    val durationSec: Int,
    val synced: Boolean,
    val lyricsData: LyricsData,
)

@Immutable
data class AudioOutputRoute(
    val label: String,
    val detail: String,
    val isBluetooth: Boolean = false,
    val isUsb: Boolean = false,
    val isWired: Boolean = false,
)

@Immutable
data class CuratedSeedPalette(
    val name: String,
    val colorArgb: Int,
) {
    companion object {
        val all = listOf(
            CuratedSeedPalette("Aria Rose", 0xFFFF5C8A.toInt()),
            CuratedSeedPalette("Electric Iris", 0xFF7C4DFF.toInt()),
            CuratedSeedPalette("Pacific", 0xFF0091EA.toInt()),
            CuratedSeedPalette("Mint", 0xFF00BFA5.toInt()),
            CuratedSeedPalette("Amber", 0xFFFF9100.toInt()),
            CuratedSeedPalette("Crimson", 0xFFE53935.toInt()),
            CuratedSeedPalette("Sage", 0xFF66BB6A.toInt()),
            CuratedSeedPalette("Slate", 0xFF5C6BC0.toInt()),
        )
    }
}
