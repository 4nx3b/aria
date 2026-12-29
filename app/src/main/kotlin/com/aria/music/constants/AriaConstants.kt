package com.aria.music.constants

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

enum class AudioQuality {
    LOW,
    MEDIUM,
    HIGH,
    AUTO,
    LOSSLESS,
    HI_RES_LOSSLESS,
    DOLBY_ATMOS,
}

enum class StreamBackend {
    INNERTUBEX,
    DIRECT_FALLBACK,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/**
 * Top-level UI design preset. Each preset defines its own layout rules,
 * locked typography/motion defaults, and future navigation/player styles
 * so adding new presets never bleeds rules across designs.
 */
enum class AriaUiPreset(
    val label: String,
    val subtitle: String,
    val lockedFont: AppFont?,
    val lockedExpressiveMotion: Boolean?,
    val defaultDynamicColor: Boolean,
    val defaultFloatingBlur: Boolean,
    val defaultArtworkScalePct: Int,
) {
    MATERIAL_3_EXPRESSIVE(
        label = "Material 3 Expressive",
        subtitle = "Google Sans Flex · Dynamic wallpaper color · Expressive springs",
        lockedFont = AppFont.GOOGLE_SANS_FLEX,
        lockedExpressiveMotion = true,
        defaultDynamicColor = true,
        defaultFloatingBlur = true,
        defaultArtworkScalePct = 100,
    ),
}

enum class AppFont(val label: String) {
    GOOGLE_SANS_FLEX("Google Sans Flex"),
    INTER("Inter"),
    LEXEND("Lexend"),
    SYSTEM("System"),
}

enum class PlayerBackdropStyle(val label: String) {
    AMBIENT("Ambient"),
    GRADIENT("Gradient"),
    FOLLOW_THEME("Follow theme"),
    SOLID("Solid"),
}

enum class NavBarStyle(val label: String) {
    ADAPTIVE("Adaptive"),
    EXPANDED("Expanded"),
    COMPACT("Compact"),
}

enum class SeekBarStyle(val label: String) {
    WAVY("Wavy"),
    FLAT("Flat"),
    PILL("Pill"),
    THICK("Thick"),
}

enum class PlayerGestureAction(val label: String) {
    LIKE("Toggle like"),
    LYRICS("Toggle lyrics"),
    AOD("Always-On Display"),
    SKIP_NEXT("Skip next"),
    NONE("Off"),
}

enum class LibrarySort(val label: String) {
    RECENT("Recent"),
    TITLE("Title"),
    ARTIST("Artist"),
    MOST_PLAYED("Most played"),
}

enum class CrossfeedPreset(
    val modeId: Int,
    val label: String,
    val subtitle: String,
) {
    OFF(0, "Off", "Direct stereo"),
    SPEAKER(1, "Speaker Angle", "Custom virtual angle"),
    BS2B(2, "BS.2B Default", "700 Hz · -4.5 dB"),
    CMOY(3, "Chu Moy", "700 Hz · -6.0 dB"),
    JMEIER(4, "Jan Meier", "650 Hz · -9.5 dB"),
}

enum class AutoMixMode(val label: String) {
    OFF("Off"),
    CROSSFADE("Crossfade"),
    SOFT_BEAT_MIX("Soft Mix"),
}

enum class PlaylistSort(val label: String) {
    DEFAULT("Original"),
    TITLE("Title"),
    ARTIST("Artist"),
    DURATION_ASC("Shortest"),
    DURATION_DESC("Longest"),
    REVERSE("Reversed"),
}

enum class LyricsProviderId(val displayName: String) {
    BETTER_LYRICS("BetterLyrics (Word-synced)"),
    SIMP_MUSIC("SimpMusic"),
    YOULY_PLUS("YouLyPlus / LyricsPlus"),
    LRCLIB("LRCLib"),
    LRCRED("LrcRed"),
    NETEASE("NetEase Cloud Music"),
    KUGOU("KuGou"),
    UNISON_PAXSENIX("Unison / PaxSenix"),
    DEEZER("Deezer (ARL token)"),
    MUSIXMATCH("Musixmatch (Experimental)"),
    YOUTUBE_MUSIC("YouTube Music"),
    YOUTUBE_CAPTIONS("YouTube Captions"),
}

enum class ReplayPeriod(val label: String, val days: Int?) {
    WEEK("7 days", 7),
    MONTH("30 days", 30),
    ALL("All time", null),
}

// YouTube session & account preference keys (compatible with Mochy's login/streaming code)
val InnerTubeCookieKey = stringPreferencesKey("inner_tube_cookie")
val VisitorDataKey = stringPreferencesKey("visitor_data")
val DataSyncIdKey = stringPreferencesKey("data_sync_id")
val AuthUserKey = stringPreferencesKey("auth_user")
val PageIdKey = stringPreferencesKey("page_id")
val AccountNameKey = stringPreferencesKey("account_name")
val AccountEmailKey = stringPreferencesKey("account_email")
val AccountChannelHandleKey = stringPreferencesKey("account_channel_handle")
val AccountPhotoUrlKey = stringPreferencesKey("account_photo_url")

// Proxy keys required by Mochy's AppProxy.kt
val ProxyEnabledKey = booleanPreferencesKey("proxy_enabled")
val ProxyUrlKey = stringPreferencesKey("proxy_url")
val ProxyTypeKey = stringPreferencesKey("proxy_type")
val ProxyUsernameKey = stringPreferencesKey("proxy_username")
val ProxyPasswordKey = stringPreferencesKey("proxy_password")

// Playback & streaming preferences
val AudioQualityKey = stringPreferencesKey("audio_quality")
val StreamBackendKey = stringPreferencesKey("stream_backend")
val DataSaverKey = booleanPreferencesKey("data_saver")
val AudioNormalizationKey = booleanPreferencesKey("audio_normalization")
val SkipSilenceKey = booleanPreferencesKey("skip_silence")
val AutoPlayRadioKey = booleanPreferencesKey("auto_play_radio")
val PersistentQueueKey = booleanPreferencesKey("persistent_queue")
val CacheMaxMbKey = intPreferencesKey("cache_max_mb")
val ReportPlaysToYouTubeKey = booleanPreferencesKey("report_plays_to_youtube")
val SwipeActionsEnabledKey = booleanPreferencesKey("swipe_actions_enabled")

// Appearance & preset preferences
val UiPresetKey = stringPreferencesKey("ui_preset")
val ThemeModeKey = stringPreferencesKey("theme_mode")
val AppFontKey = stringPreferencesKey("app_font")
val PlayerBackdropStyleKey = stringPreferencesKey("player_backdrop_style")
val CanvasMotionEnabledKey = booleanPreferencesKey("canvas_motion_enabled")
val PlayerDoubleTapActionKey = stringPreferencesKey("player_double_tap_action")
val ForceTabletLayoutKey = booleanPreferencesKey("force_tablet_layout")
val UiScaleKey = floatPreferencesKey("ui_scale")
val DynamicColorKey = booleanPreferencesKey("dynamic_color")
val SeedColorKey = intPreferencesKey("seed_color")
val AmoledDarkKey = booleanPreferencesKey("amoled_dark")
val SofterLightKey = booleanPreferencesKey("softer_light")
val FloatingBlurKey = booleanPreferencesKey("floating_blur")
val ExpressiveMotionKey = booleanPreferencesKey("expressive_motion")
val ArtworkPlayerThemeKey = booleanPreferencesKey("artwork_player_theme")

// Lyrics preferences
val LyricsProviderOrderKey = stringPreferencesKey("lyrics_provider_order")
val DisabledLyricsProvidersKey = stringPreferencesKey("disabled_lyrics_providers")
val LyricsWordSweepKey = booleanPreferencesKey("lyrics_word_sweep")
val LyricsKeepScreenOnKey = booleanPreferencesKey("lyrics_keep_screen_on")
val LyricsFontScaleKey = floatPreferencesKey("lyrics_font_scale")
val LyricsSyncOffsetMsKey = longPreferencesKey("lyrics_sync_offset_ms")
val LyricsRomanizeKey = booleanPreferencesKey("lyrics_romanize")
val LyricsTranslateLangKey = stringPreferencesKey("lyrics_translate_lang")
val LyricsTranslateEndpointKey = stringPreferencesKey("lyrics_translate_endpoint")
val LyricsTranslateApiKeyKey = stringPreferencesKey("lyrics_translate_api_key")
val LyricsTranslateModelKey = stringPreferencesKey("lyrics_translate_model")
val PaxSenixEndpointKey = stringPreferencesKey("paxsenix_endpoint")
val PaxSenixApiKeyKey = stringPreferencesKey("paxsenix_api_key")
val DeezerArlKey = stringPreferencesKey("deezer_arl")
val MusixmatchTokenKey = stringPreferencesKey("musixmatch_token")

// Equalizer & audiophile DSP preferences
val EqEnabledKey = booleanPreferencesKey("eq_enabled")
val EqTenBandKey = booleanPreferencesKey("eq_ten_band")
val EqPresetKey = stringPreferencesKey("eq_preset")
val EqBandLevelsKey = stringPreferencesKey("eq_band_levels")
val Eq10BandLevelsKey = stringPreferencesKey("eq_10_band_levels")
val BassBoostKey = intPreferencesKey("bass_boost")
val VirtualizerKey = intPreferencesKey("virtualizer")
val ReverbStrengthKey = intPreferencesKey("reverb_strength")
val BitPerfectModeKey = booleanPreferencesKey("bit_perfect_mode")
val CrossfeedPresetKey = stringPreferencesKey("crossfeed_preset")
val CrossfeedSpeakerAngleKey = intPreferencesKey("crossfeed_speaker_angle")
val AutoMixModeKey = stringPreferencesKey("automix_mode")
val CrossfadeSecondsKey = intPreferencesKey("crossfade_seconds")
val SponsorBlockEnabledKey = booleanPreferencesKey("sponsor_block_enabled")
val SpectrumVisualizerKey = booleanPreferencesKey("spectrum_visualizer")
val AiContentFilterKey = booleanPreferencesKey("ai_content_filter")
val OnboardingCompletedKey = booleanPreferencesKey("onboarding_completed")

// Wave 5: Social, Scrobbling, Cloud Sync & Listen Together
val LastFmApiKeyKey = stringPreferencesKey("lastfm_api_key")
val LastFmApiSecretKey = stringPreferencesKey("lastfm_api_secret")
val LastFmUsernameKey = stringPreferencesKey("lastfm_username")
val LastFmSessionKeyKey = stringPreferencesKey("lastfm_session_key")
val ListenBrainzTokenKey = stringPreferencesKey("listenbrainz_token")
val DiscordTokenKey = stringPreferencesKey("discord_token")
val WebDavUrlKey = stringPreferencesKey("webdav_url")
val WebDavUserKey = stringPreferencesKey("webdav_user")
val WebDavPasswordKey = stringPreferencesKey("webdav_password")
val ListenTogetherServerKey = stringPreferencesKey("listen_together_server")
val ListenTogetherNameKey = stringPreferencesKey("listen_together_name")

// Wave 6: Recognition, Multi-Source Audio Router & Multi-Account Switcher
val AudioSourceOrderKey = stringPreferencesKey("audio_source_order")
val SoundCloudClientIdKey = stringPreferencesKey("soundcloud_client_id")
val QobuzInstanceUrlKey = stringPreferencesKey("qobuz_instance_url")
val TidalInstanceUrlKey = stringPreferencesKey("tidal_instance_url")
val SpotifyBearerTokenKey = stringPreferencesKey("spotify_bearer_token")
val TelegramBotTokenKey = stringPreferencesKey("telegram_bot_token")
val RecognitionEndpointUrlKey = stringPreferencesKey("recognition_endpoint_url")
val RecognitionApiTokenKey = stringPreferencesKey("recognition_api_token")
val SavedAccountsJsonKey = stringPreferencesKey("saved_accounts_json")

// Diagnostics & automatic crash-log export
val AutoSaveCrashLogsKey = booleanPreferencesKey("auto_save_crash_logs")
val CrashLogFolderUriKey = stringPreferencesKey("crash_log_folder_uri")
val CrashLogFolderLabelKey = stringPreferencesKey("crash_log_folder_label")

// Sora Wave 1: Player Layout Studio
val SeekBarStyleKey = stringPreferencesKey("seek_bar_style")
val ArtworkRadiusDpKey = intPreferencesKey("artwork_radius_dp")
val ArtworkScalePctKey = intPreferencesKey("artwork_scale_pct")
val ShowBottomRoutePillKey = booleanPreferencesKey("show_bottom_route_pill")

// Sora Wave 2: Pro Audio Lab & Rust DSP
val EightDSpeedKey = intPreferencesKey("eight_d_speed")
val StageWidthPctKey = intPreferencesKey("stage_width_pct")
val TubeWarmthKey = intPreferencesKey("tube_warmth")
val CompAmountKey = intPreferencesKey("comp_amount")
val PeqEnabledKey = booleanPreferencesKey("peq_enabled")
val PeqProfileJsonKey = stringPreferencesKey("peq_profile_json")
val DeviceAudioProfilesJsonKey = stringPreferencesKey("device_audio_profiles_json")
val AutoSwitchDeviceProfileKey = booleanPreferencesKey("auto_switch_device_profile")

// Sora Wave 3: Lyrics Customizer & Floating Pill
val LyricsCenteredKey = booleanPreferencesKey("lyrics_centered")
val LyricsInactiveBlurKey = booleanPreferencesKey("lyrics_inactive_blur")
val LyricsLineSpacingKey = floatPreferencesKey("lyrics_line_spacing")

// Sora Wave 6: TV / D-Pad Focus Layout Mode
val TvFocusModeKey = booleanPreferencesKey("tv_focus_mode")

// Navigation Bar & Mini Player Live Customization
val NavBarStyleKey = stringPreferencesKey("nav_bar_style")
val NavBarHeightDpKey = intPreferencesKey("nav_bar_height_dp")
val NavBarCornerPctKey = intPreferencesKey("nav_bar_corner_pct")
val NavBarHorizontalPaddingDpKey = intPreferencesKey("nav_bar_horizontal_padding_dp")
val NavBarBottomMarginDpKey = intPreferencesKey("nav_bar_bottom_margin_dp")
val MiniPlayerHeightDpKey = intPreferencesKey("mini_player_height_dp")
val MiniPlayerCornerDpKey = intPreferencesKey("mini_player_corner_dp")
val MiniPlayerArtCornerDpKey = intPreferencesKey("mini_player_art_corner_dp")
val MiniPlayerHorizontalPaddingDpKey = intPreferencesKey("mini_player_horizontal_padding_dp")
val MiniPlayerGapDpKey = intPreferencesKey("mini_player_gap_dp")
val MiniPlayerShowProgressKey = booleanPreferencesKey("mini_player_show_progress")
val MiniPlayerWavyProgressKey = booleanPreferencesKey("mini_player_wavy_progress")
val MiniPlayerShowPrevNextKey = booleanPreferencesKey("mini_player_show_prev_next")
val MiniPlayerShowLiveBarsKey = booleanPreferencesKey("mini_player_show_live_bars")
