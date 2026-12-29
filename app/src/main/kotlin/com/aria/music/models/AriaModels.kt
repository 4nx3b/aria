package com.aria.music.models

import androidx.compose.runtime.Immutable
import com.aria.music.constants.AppFont
import com.aria.music.constants.AriaUiPreset
import com.aria.music.constants.AudioQuality
import com.aria.music.constants.AutoMixMode
import com.aria.music.constants.CrossfeedPreset
import com.aria.music.constants.LyricsProviderId
import com.aria.music.constants.NavBarStyle
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.constants.PlayerGestureAction
import com.aria.music.constants.SeekBarStyle
import com.aria.music.constants.StreamBackend
import com.aria.music.constants.ThemeMode
import com.aria.music.sources.AudioSourceId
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
    val replayGainDb: Double? = null,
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
    val bitDepth: Int? = null,
    val channelCount: Int = 2,
    val replayGainDb: Double? = null,
) {
    /** Equivalent uncompressed PCM bitrate (e.g., 44.1 kHz × 16-bit × 2ch = 1411 kbps). */
    val nominalPcmKbps: Int?
        get() {
            val sr = sampleRateHz ?: return null
            val bd = bitDepth ?: return null
            if (sr <= 0 || bd <= 0 || channelCount <= 0) return null
            return ((sr.toLong() * bd * channelCount) / 1000L).toInt()
        }

    val qualityTierBadge: String
        get() = when {
            codec.equals("FLAC", true) && (sampleRateHz ?: 0) > 48_000 -> "Hi-Res"
            codec.equals("FLAC", true) || codec.equals("WAV", true) || codec.equals("ALAC", true) -> "Lossless"
            codec.equals("OPUS", true) && bitrateKbps >= 120 -> "HQ Opus"
            codec.equals("AAC", true) && bitrateKbps >= 192 -> "HQ AAC"
            bitrateKbps >= 256 -> "High"
            else -> codec.uppercase()
        }

    val shortBadge: String
        get() = buildString {
            append(codec.uppercase())
            if (bitrateKbps > 0) append(" $bitrateKbps")
            if (bitDepth != null && bitDepth > 0) append(" · ${bitDepth}b")
            if (sampleRateHz != null && sampleRateHz > 0) {
                val khz = sampleRateHz / 1000.0
                val formatted = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}kHz" else String.format(java.util.Locale.US, "%.1fkHz", khz)
                append(" · $formatted")
            }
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
    val uiPreset: AriaUiPreset = AriaUiPreset.MATERIAL_3_EXPRESSIVE,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val appFont: AppFont = AppFont.GOOGLE_SANS_FLEX,
    val playerBackdropStyle: PlayerBackdropStyle = PlayerBackdropStyle.AMBIENT,
    val canvasMotionEnabled: Boolean = true,
    val playerDoubleTapAction: PlayerGestureAction = PlayerGestureAction.LIKE,
    val forceTabletLayout: Boolean = false,
    val uiScale: Float = 1.0f,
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
    val lyricsCentered: Boolean = false,
    val lyricsInactiveBlur: Boolean = false,
    val lyricsLineSpacing: Float = 1.25f,
    val lyricsSyncOffsetMs: Long = 0L,
    val lyricsRomanize: Boolean = false,
    val lyricsTranslateLang: String = "en",
    val lyricsTranslateEndpoint: String = "",
    val lyricsTranslateApiKey: String = "",
    val lyricsTranslateModel: String = "gpt-4o-mini",
    val paxsenixEndpoint: String = "https://lyrics.paxsenix.org",
    val paxsenixApiKey: String = "",
    val deezerArl: String = "",
    val musixmatchToken: String = "",
    val eqEnabled: Boolean = false,
    val eqTenBand: Boolean = false,
    val eqPresetId: String = "flat",
    val eqBandLevels: List<Int> = listOf(0, 0, 0, 0, 0),
    val eq10BandLevels: List<Int> = listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val reverbStrength: Int = 0,
    val bitPerfectMode: Boolean = false,
    val crossfeedPreset: CrossfeedPreset = CrossfeedPreset.OFF,
    val crossfeedSpeakerAngle: Int = 60,
    val autoMixMode: AutoMixMode = AutoMixMode.OFF,
    val crossfadeSeconds: Int = 0,
    val sponsorBlockEnabled: Boolean = true,
    val spectrumVisualizerEnabled: Boolean = true,
    val aiContentFilter: Boolean = false,
    val onboardingCompleted: Boolean = true,
    // Wave 5: Social, Scrobbling, Cloud Sync & Listen Together
    val lastFmApiKey: String = "",
    val lastFmApiSecret: String = "",
    val lastFmUsername: String = "",
    val lastFmSessionKey: String = "",
    val listenBrainzToken: String = "",
    val discordToken: String = "",
    val webDavUrl: String = "",
    val webDavUser: String = "",
    val webDavPassword: String = "",
    val listenTogetherServer: String = "",
    val listenTogetherName: String = "",
    // Wave 6: Multi-Source Router & Recognition
    val audioSourceOrder: List<AudioSourceId> = AudioSourceId.entries,
    val soundCloudClientId: String = "",
    val qobuzInstanceUrl: String = "",
    val tidalInstanceUrl: String = "",
    val spotifyBearerToken: String = "",
    val telegramBotToken: String = "",
    val recognitionEndpointUrl: String = "",
    val recognitionApiToken: String = "",
    // Diagnostics & automatic crash-log saving
    val autoSaveCrashLogs: Boolean = true,
    val crashLogFolderUri: String = "",
    val crashLogFolderLabel: String = "",
    // Sora Wave 1: Player Layout Studio
    val seekBarStyle: SeekBarStyle = SeekBarStyle.WAVY,
    val artworkRadiusDp: Int = 24,
    val artworkScalePct: Int = 100,
    val showBottomRoutePill: Boolean = true,
    // Sora Wave 2: Pro Audio Lab & Rust DSP
    val eightDSpeed: Int = 0,
    val stageWidthPct: Int = 100,
    val tubeWarmth: Int = 0,
    val compAmount: Int = 0,
    val peqEnabled: Boolean = false,
    val peqProfileJson: String = "",
    val deviceAudioProfilesJson: String = "",
    val autoSwitchDeviceProfile: Boolean = false,
    // Sora Wave 6: TV / D-Pad Focus Layout Mode
    val tvFocusMode: Boolean = false,
    // Navigation Bar & Mini Player Live Customization
    val navBarStyle: NavBarStyle = NavBarStyle.ADAPTIVE,
    val navBarHeightDp: Int = 66,
    val navBarCornerPct: Int = 100,
    val navBarHorizontalPaddingDp: Int = 14,
    val navBarBottomMarginDp: Int = 10,
    val miniPlayerHeightDp: Int = 64,
    val miniPlayerCornerDp: Int = 26,
    val miniPlayerArtCornerDp: Int = 14,
    val miniPlayerHorizontalPaddingDp: Int = 12,
    val miniPlayerGapDp: Int = 8,
    val miniPlayerShowProgress: Boolean = true,
    val miniPlayerWavyProgress: Boolean = true,
    val miniPlayerShowPrevNext: Boolean = false,
    val miniPlayerShowLiveBars: Boolean = true,
) {
    companion object {
        /** Smoothly resamples 5-band EQ levels to 10-band or vice-versa. */
        fun resampleEqBands(source: List<Int>, targetSize: Int): List<Int> {
            if (source.isEmpty()) return List(targetSize) { 0 }
            if (source.size == targetSize) return source
            if (targetSize <= 1) return listOf(source.first())
            return List(targetSize) { idx ->
                val pos = (idx * (source.size - 1)).toFloat() / (targetSize - 1).toFloat()
                val lo = pos.toInt().coerceIn(0, source.lastIndex)
                val hi = (lo + 1).coerceIn(0, source.lastIndex)
                val frac = pos - lo
                (source[lo] * (1f - frac) + source[hi] * frac).toInt().coerceIn(-1500, 1500)
            }
        }
    }
}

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
