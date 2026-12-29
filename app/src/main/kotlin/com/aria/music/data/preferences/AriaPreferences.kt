package com.aria.music.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.aria.music.constants.AccountChannelHandleKey
import com.aria.music.constants.AccountEmailKey
import com.aria.music.constants.AccountNameKey
import com.aria.music.constants.AccountPhotoUrlKey
import com.aria.music.constants.AiContentFilterKey
import com.aria.music.constants.AmoledDarkKey
import com.aria.music.constants.AppFont
import com.aria.music.constants.AppFontKey
import com.aria.music.constants.AriaUiPreset
import com.aria.music.constants.ArtworkPlayerThemeKey
import com.aria.music.constants.AudioNormalizationKey
import com.aria.music.constants.AudioQuality
import com.aria.music.constants.AudioQualityKey
import com.aria.music.constants.AudioSourceOrderKey
import com.aria.music.constants.AuthUserKey
import com.aria.music.constants.AutoMixMode
import com.aria.music.constants.AutoMixModeKey
import com.aria.music.constants.AutoPlayRadioKey
import com.aria.music.constants.AutoSaveCrashLogsKey
import com.aria.music.constants.BassBoostKey
import com.aria.music.constants.BitPerfectModeKey
import com.aria.music.constants.CacheMaxMbKey
import com.aria.music.constants.CrashLogFolderLabelKey
import com.aria.music.constants.CrashLogFolderUriKey
import com.aria.music.constants.CrossfadeSecondsKey
import com.aria.music.constants.CrossfeedPreset
import com.aria.music.constants.CrossfeedPresetKey
import com.aria.music.constants.CrossfeedSpeakerAngleKey
import com.aria.music.constants.DataSaverKey
import com.aria.music.constants.DataSyncIdKey
import com.aria.music.constants.DeezerArlKey
import com.aria.music.constants.DisabledLyricsProvidersKey
import com.aria.music.constants.DiscordTokenKey
import com.aria.music.constants.DynamicColorKey
import com.aria.music.constants.Eq10BandLevelsKey
import com.aria.music.constants.EqBandLevelsKey
import com.aria.music.constants.EqEnabledKey
import com.aria.music.constants.EqPresetKey
import com.aria.music.constants.EqTenBandKey
import com.aria.music.constants.ExpressiveMotionKey
import com.aria.music.constants.FloatingBlurKey
import com.aria.music.constants.ForceTabletLayoutKey
import com.aria.music.constants.CanvasMotionEnabledKey
import com.aria.music.constants.InnerTubeCookieKey
import com.aria.music.constants.LastFmApiKeyKey
import com.aria.music.constants.LastFmApiSecretKey
import com.aria.music.constants.LastFmSessionKeyKey
import com.aria.music.constants.LastFmUsernameKey
import com.aria.music.constants.ListenBrainzTokenKey
import com.aria.music.constants.ListenTogetherNameKey
import com.aria.music.constants.ListenTogetherServerKey
import com.aria.music.constants.QobuzInstanceUrlKey
import com.aria.music.constants.RecognitionApiTokenKey
import com.aria.music.constants.RecognitionEndpointUrlKey
import com.aria.music.constants.SavedAccountsJsonKey
import com.aria.music.constants.SoundCloudClientIdKey
import com.aria.music.constants.SpotifyBearerTokenKey
import com.aria.music.constants.TelegramBotTokenKey
import com.aria.music.constants.TidalInstanceUrlKey
import com.aria.music.constants.WebDavPasswordKey
import com.aria.music.constants.WebDavUrlKey
import com.aria.music.constants.WebDavUserKey
import com.aria.music.sources.AudioSourceId
import com.aria.music.constants.LyricsCenteredKey
import com.aria.music.constants.LyricsFontScaleKey
import com.aria.music.constants.LyricsInactiveBlurKey
import com.aria.music.constants.LyricsKeepScreenOnKey
import com.aria.music.constants.LyricsLineSpacingKey
import com.aria.music.constants.LyricsProviderId
import com.aria.music.constants.LyricsProviderOrderKey
import com.aria.music.constants.LyricsRomanizeKey
import com.aria.music.constants.LyricsSyncOffsetMsKey
import com.aria.music.constants.LyricsTranslateApiKeyKey
import com.aria.music.constants.LyricsTranslateEndpointKey
import com.aria.music.constants.LyricsTranslateLangKey
import com.aria.music.constants.LyricsTranslateModelKey
import com.aria.music.constants.LyricsWordSweepKey
import com.aria.music.constants.MusixmatchTokenKey
import com.aria.music.constants.MiniPlayerArtCornerDpKey
import com.aria.music.constants.MiniPlayerCornerDpKey
import com.aria.music.constants.MiniPlayerGapDpKey
import com.aria.music.constants.MiniPlayerHeightDpKey
import com.aria.music.constants.MiniPlayerHorizontalPaddingDpKey
import com.aria.music.constants.MiniPlayerShowLiveBarsKey
import com.aria.music.constants.MiniPlayerShowPrevNextKey
import com.aria.music.constants.MiniPlayerShowProgressKey
import com.aria.music.constants.MiniPlayerWavyProgressKey
import com.aria.music.constants.NavBarBottomMarginDpKey
import com.aria.music.constants.NavBarCornerPctKey
import com.aria.music.constants.NavBarHeightDpKey
import com.aria.music.constants.NavBarHorizontalPaddingDpKey
import com.aria.music.constants.NavBarStyle
import com.aria.music.constants.NavBarStyleKey
import com.aria.music.constants.OnboardingCompletedKey
import com.aria.music.constants.PageIdKey
import com.aria.music.constants.PaxSenixApiKeyKey
import com.aria.music.constants.PaxSenixEndpointKey
import com.aria.music.constants.PersistentQueueKey
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.constants.PlayerBackdropStyleKey
import com.aria.music.constants.PlayerDoubleTapActionKey
import com.aria.music.constants.PlayerGestureAction
import com.aria.music.constants.ReportPlaysToYouTubeKey
import com.aria.music.constants.ReverbStrengthKey
import com.aria.music.constants.SeedColorKey
import com.aria.music.constants.SeekBarStyle
import com.aria.music.constants.SeekBarStyleKey
import com.aria.music.constants.ShowBottomRoutePillKey
import com.aria.music.constants.ArtworkRadiusDpKey
import com.aria.music.constants.ArtworkScalePctKey
import com.aria.music.constants.AutoSwitchDeviceProfileKey
import com.aria.music.constants.CompAmountKey
import com.aria.music.constants.DeviceAudioProfilesJsonKey
import com.aria.music.constants.EightDSpeedKey
import com.aria.music.constants.PeqEnabledKey
import com.aria.music.constants.PeqProfileJsonKey
import com.aria.music.constants.StageWidthPctKey
import com.aria.music.constants.TubeWarmthKey
import com.aria.music.constants.TvFocusModeKey
import com.aria.music.constants.UiPresetKey
import com.aria.music.constants.SkipSilenceKey
import com.aria.music.constants.SofterLightKey
import com.aria.music.constants.SpectrumVisualizerKey
import com.aria.music.constants.SponsorBlockEnabledKey
import com.aria.music.constants.StreamBackend
import com.aria.music.constants.StreamBackendKey
import com.aria.music.constants.SwipeActionsEnabledKey
import com.aria.music.constants.ThemeMode
import com.aria.music.constants.ThemeModeKey
import com.aria.music.constants.UiScaleKey
import com.aria.music.constants.VirtualizerKey
import com.aria.music.constants.VisitorDataKey
import com.aria.music.extensions.toEnum
import com.aria.music.models.AccountProfile
import com.aria.music.models.AriaSettings
import com.music.innertube.YouTube
import com.music.innertube.utils.extractBrandPageId
import com.music.innertube.utils.hasYouTubeAuthCookie
import com.music.innertube.utils.normalizeDataSyncId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "aria_settings")

@Singleton
class AriaPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val settingsFlow: Flow<AriaSettings> = context.dataStore.data.map { prefs ->
        val orderRaw = prefs[LyricsProviderOrderKey]
        val order = if (orderRaw.isNullOrBlank()) {
            LyricsProviderId.entries
        } else {
            val parsed = orderRaw.split(",").mapNotNull { name ->
                runCatching { LyricsProviderId.valueOf(name) }.getOrNull()
            }
            (parsed + LyricsProviderId.entries).distinct()
        }
        val disabledRaw = prefs[DisabledLyricsProvidersKey].orEmpty()
        val disabled = disabledRaw.split(",").mapNotNull { name ->
            runCatching { LyricsProviderId.valueOf(name) }.getOrNull()
        }.toSet()
        val eqLevelsRaw = prefs[EqBandLevelsKey]
        val eqLevels = if (eqLevelsRaw.isNullOrBlank()) {
            listOf(0, 0, 0, 0, 0)
        } else {
            eqLevelsRaw.split(",").mapNotNull { it.toIntOrNull() }.ifEmpty { listOf(0, 0, 0, 0, 0) }
        }
        val eq10LevelsRaw = prefs[Eq10BandLevelsKey]
        val eq10Levels = if (eq10LevelsRaw.isNullOrBlank()) {
            AriaSettings.resampleEqBands(eqLevels, 10)
        } else {
            val parsed10 = eq10LevelsRaw.split(",").mapNotNull { it.toIntOrNull() }
            if (parsed10.size == 10) parsed10 else AriaSettings.resampleEqBands(eqLevels, 10)
        }
        val srcOrderRaw = prefs[AudioSourceOrderKey]
        val srcOrder = if (srcOrderRaw.isNullOrBlank()) {
            AudioSourceId.entries
        } else {
            val parsed = srcOrderRaw.split(",").mapNotNull { name ->
                runCatching { AudioSourceId.valueOf(name) }.getOrNull()
            }
            (parsed + AudioSourceId.entries).distinct()
        }
        val uiPreset = prefs[UiPresetKey].toEnum(AriaUiPreset.MATERIAL_3_EXPRESSIVE)
        AriaSettings(
            audioQuality = prefs[AudioQualityKey].toEnum(AudioQuality.AUTO),
            streamBackend = prefs[StreamBackendKey].toEnum(StreamBackend.INNERTUBEX),
            dataSaver = prefs[DataSaverKey] ?: false,
            audioNormalization = prefs[AudioNormalizationKey] ?: true,
            skipSilence = prefs[SkipSilenceKey] ?: false,
            autoPlayRadio = prefs[AutoPlayRadioKey] ?: true,
            persistentQueue = prefs[PersistentQueueKey] ?: true,
            cacheMaxMb = prefs[CacheMaxMbKey] ?: 1024,
            reportPlaysToYouTube = prefs[ReportPlaysToYouTubeKey] ?: true,
            uiPreset = uiPreset,
            themeMode = prefs[ThemeModeKey].toEnum(ThemeMode.DARK),
            appFont = uiPreset.lockedFont ?: prefs[AppFontKey].toEnum(AppFont.GOOGLE_SANS_FLEX),
            playerBackdropStyle = prefs[PlayerBackdropStyleKey].toEnum(PlayerBackdropStyle.AMBIENT),
            canvasMotionEnabled = prefs[CanvasMotionEnabledKey] ?: true,
            playerDoubleTapAction = prefs[PlayerDoubleTapActionKey].toEnum(PlayerGestureAction.LIKE),
            forceTabletLayout = prefs[ForceTabletLayoutKey] ?: false,
            uiScale = (prefs[UiScaleKey] ?: 1.0f).coerceIn(0.85f, 1.25f),
            swipeActionsEnabled = prefs[SwipeActionsEnabledKey] ?: true,
            dynamicColor = prefs[DynamicColorKey] ?: uiPreset.defaultDynamicColor,
            seedColorArgb = prefs[SeedColorKey] ?: 0xFFFF5C8A.toInt(),
            amoledDark = prefs[AmoledDarkKey] ?: false,
            softerLight = prefs[SofterLightKey] ?: false,
            floatingBlur = prefs[FloatingBlurKey] ?: uiPreset.defaultFloatingBlur,
            expressiveMotion = uiPreset.lockedExpressiveMotion ?: (prefs[ExpressiveMotionKey] ?: true),
            artworkPlayerTheme = prefs[ArtworkPlayerThemeKey] ?: true,
            lyricsProviderOrder = order,
            disabledLyricsProviders = disabled,
            lyricsWordSweep = prefs[LyricsWordSweepKey] ?: true,
            lyricsKeepScreenOn = prefs[LyricsKeepScreenOnKey] ?: true,
            lyricsFontScale = prefs[LyricsFontScaleKey] ?: 1.0f,
            lyricsCentered = prefs[LyricsCenteredKey] ?: false,
            lyricsInactiveBlur = prefs[LyricsInactiveBlurKey] ?: false,
            lyricsLineSpacing = (prefs[LyricsLineSpacingKey] ?: 1.25f).coerceIn(1.0f, 1.8f),
            lyricsSyncOffsetMs = prefs[LyricsSyncOffsetMsKey] ?: 0L,
            lyricsRomanize = prefs[LyricsRomanizeKey] ?: false,
            lyricsTranslateLang = prefs[LyricsTranslateLangKey]?.ifBlank { "en" } ?: "en",
            lyricsTranslateEndpoint = prefs[LyricsTranslateEndpointKey].orEmpty(),
            lyricsTranslateApiKey = prefs[LyricsTranslateApiKeyKey].orEmpty(),
            lyricsTranslateModel = prefs[LyricsTranslateModelKey]?.ifBlank { "gpt-4o-mini" } ?: "gpt-4o-mini",
            paxsenixEndpoint = prefs[PaxSenixEndpointKey]?.ifBlank { "https://lyrics.paxsenix.org" } ?: "https://lyrics.paxsenix.org",
            paxsenixApiKey = prefs[PaxSenixApiKeyKey].orEmpty(),
            deezerArl = prefs[DeezerArlKey].orEmpty(),
            musixmatchToken = prefs[MusixmatchTokenKey].orEmpty(),
            eqEnabled = prefs[EqEnabledKey] ?: false,
            eqTenBand = prefs[EqTenBandKey] ?: false,
            eqPresetId = prefs[EqPresetKey] ?: "flat",
            eqBandLevels = eqLevels,
            eq10BandLevels = eq10Levels,
            bassBoostStrength = prefs[BassBoostKey] ?: 0,
            virtualizerStrength = prefs[VirtualizerKey] ?: 0,
            reverbStrength = prefs[ReverbStrengthKey] ?: 0,
            bitPerfectMode = prefs[BitPerfectModeKey] ?: false,
            crossfeedPreset = prefs[CrossfeedPresetKey].toEnum(CrossfeedPreset.OFF),
            crossfeedSpeakerAngle = (prefs[CrossfeedSpeakerAngleKey] ?: 60).coerceIn(30, 180),
            autoMixMode = prefs[AutoMixModeKey].toEnum(AutoMixMode.OFF),
            crossfadeSeconds = prefs[CrossfadeSecondsKey] ?: 0,
            sponsorBlockEnabled = prefs[SponsorBlockEnabledKey] ?: true,
            spectrumVisualizerEnabled = prefs[SpectrumVisualizerKey] ?: true,
            aiContentFilter = prefs[AiContentFilterKey] ?: false,
            onboardingCompleted = prefs[OnboardingCompletedKey] ?: true,
            lastFmApiKey = prefs[LastFmApiKeyKey].orEmpty(),
            lastFmApiSecret = prefs[LastFmApiSecretKey].orEmpty(),
            lastFmUsername = prefs[LastFmUsernameKey].orEmpty(),
            lastFmSessionKey = prefs[LastFmSessionKeyKey].orEmpty(),
            listenBrainzToken = prefs[ListenBrainzTokenKey].orEmpty(),
            discordToken = prefs[DiscordTokenKey].orEmpty(),
            webDavUrl = prefs[WebDavUrlKey].orEmpty(),
            webDavUser = prefs[WebDavUserKey].orEmpty(),
            webDavPassword = prefs[WebDavPasswordKey].orEmpty(),
            listenTogetherServer = prefs[ListenTogetherServerKey].orEmpty(),
            listenTogetherName = prefs[ListenTogetherNameKey].orEmpty(),
            audioSourceOrder = srcOrder,
            soundCloudClientId = prefs[SoundCloudClientIdKey].orEmpty(),
            qobuzInstanceUrl = prefs[QobuzInstanceUrlKey].orEmpty(),
            tidalInstanceUrl = prefs[TidalInstanceUrlKey].orEmpty(),
            spotifyBearerToken = prefs[SpotifyBearerTokenKey].orEmpty(),
            telegramBotToken = prefs[TelegramBotTokenKey].orEmpty(),
            recognitionEndpointUrl = prefs[RecognitionEndpointUrlKey].orEmpty(),
            recognitionApiToken = prefs[RecognitionApiTokenKey].orEmpty(),
            autoSaveCrashLogs = prefs[AutoSaveCrashLogsKey] ?: true,
            crashLogFolderUri = prefs[CrashLogFolderUriKey].orEmpty(),
            crashLogFolderLabel = prefs[CrashLogFolderLabelKey].orEmpty(),
            seekBarStyle = prefs[SeekBarStyleKey].toEnum(SeekBarStyle.WAVY),
            artworkRadiusDp = (prefs[ArtworkRadiusDpKey] ?: 24).coerceIn(8, 40),
            artworkScalePct = (prefs[ArtworkScalePctKey] ?: uiPreset.defaultArtworkScalePct).coerceIn(65, 110),
            showBottomRoutePill = prefs[ShowBottomRoutePillKey] ?: true,
            eightDSpeed = (prefs[EightDSpeedKey] ?: 0).coerceIn(0, 1000),
            stageWidthPct = (prefs[StageWidthPctKey] ?: 100).coerceIn(0, 200),
            tubeWarmth = (prefs[TubeWarmthKey] ?: 0).coerceIn(0, 1000),
            compAmount = (prefs[CompAmountKey] ?: 0).coerceIn(0, 1000),
            peqEnabled = prefs[PeqEnabledKey] ?: false,
            peqProfileJson = prefs[PeqProfileJsonKey].orEmpty(),
            deviceAudioProfilesJson = prefs[DeviceAudioProfilesJsonKey].orEmpty(),
            autoSwitchDeviceProfile = prefs[AutoSwitchDeviceProfileKey] ?: false,
            tvFocusMode = prefs[TvFocusModeKey] ?: false,
            navBarStyle = prefs[NavBarStyleKey].toEnum(NavBarStyle.ADAPTIVE),
            navBarHeightDp = (prefs[NavBarHeightDpKey] ?: 66).coerceIn(52, 82),
            navBarCornerPct = (prefs[NavBarCornerPctKey] ?: 100).coerceIn(20, 100),
            navBarHorizontalPaddingDp = (prefs[NavBarHorizontalPaddingDpKey] ?: 14).coerceIn(4, 36),
            navBarBottomMarginDp = (prefs[NavBarBottomMarginDpKey] ?: 10).coerceIn(4, 28),
            miniPlayerHeightDp = (prefs[MiniPlayerHeightDpKey] ?: 64).coerceIn(54, 82),
            miniPlayerCornerDp = (prefs[MiniPlayerCornerDpKey] ?: 26).coerceIn(10, 38),
            miniPlayerArtCornerDp = (prefs[MiniPlayerArtCornerDpKey] ?: 14).coerceIn(4, 32),
            miniPlayerHorizontalPaddingDp = (prefs[MiniPlayerHorizontalPaddingDpKey] ?: 12).coerceIn(4, 28),
            miniPlayerGapDp = (prefs[MiniPlayerGapDpKey] ?: 8).coerceIn(2, 20),
            miniPlayerShowProgress = prefs[MiniPlayerShowProgressKey] ?: true,
            miniPlayerWavyProgress = prefs[MiniPlayerWavyProgressKey] ?: true,
            miniPlayerShowPrevNext = prefs[MiniPlayerShowPrevNextKey] ?: false,
            miniPlayerShowLiveBars = prefs[MiniPlayerShowLiveBarsKey] ?: true,
        )
    }

    val accountFlow: Flow<AccountProfile> = context.dataStore.data.map { prefs ->
        val cookie = prefs[InnerTubeCookieKey]
        AccountProfile(
            signedIn = hasYouTubeAuthCookie(cookie),
            name = prefs[AccountNameKey].orEmpty(),
            email = prefs[AccountEmailKey].orEmpty(),
            channelHandle = prefs[AccountChannelHandleKey].orEmpty(),
            photoUrl = prefs[AccountPhotoUrlKey].orEmpty(),
        )
    }

    suspend fun restoreYouTubeSession() {
        val prefs = context.dataStore.data.first()
        val cookie = prefs[InnerTubeCookieKey]
        val visitorData = prefs[VisitorDataKey]
        val rawDataSyncId = prefs[DataSyncIdKey]
        val authUser = prefs[AuthUserKey]
        val explicitPageId = prefs[PageIdKey]
        val pageId = extractBrandPageId(explicitPageId, rawDataSyncId)
        YouTube.cookie = cookie?.takeIf { hasYouTubeAuthCookie(it) }
        YouTube.visitorData = visitorData?.takeIf { it.isNotBlank() }
        YouTube.dataSyncId = pageId ?: normalizeDataSyncId(rawDataSyncId)
        YouTube.authUser = authUser?.takeIf { it.isNotBlank() }
        YouTube.pageId = pageId
        YouTube.useLoginForBrowse = YouTube.cookie != null
    }

    suspend fun signOutYouTube() {
        context.dataStore.edit { prefs ->
            prefs.remove(InnerTubeCookieKey)
            prefs.remove(DataSyncIdKey)
            prefs.remove(AuthUserKey)
            prefs.remove(PageIdKey)
            prefs.remove(AccountNameKey)
            prefs.remove(AccountEmailKey)
            prefs.remove(AccountChannelHandleKey)
            prefs.remove(AccountPhotoUrlKey)
        }
        YouTube.cookie = null
        YouTube.dataSyncId = null
        YouTube.authUser = null
        YouTube.pageId = null
        YouTube.useLoginForBrowse = false
    }

    /** #49 Multi-account quick switcher: stores saved YouTube Music sessions in DataStore JSON. */
    @kotlinx.serialization.Serializable
    data class SavedYouTubeSlot(
        val id: String,
        val name: String,
        val email: String,
        val cookie: String,
        val visitorData: String = "",
        val dataSyncId: String = "",
        val authUser: String = "",
        val pageId: String = "",
        val photoUrl: String = "",
    )

    private val slotsJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    val savedAccountsFlow: Flow<List<SavedYouTubeSlot>> = context.dataStore.data.map { prefs ->
        val raw = prefs[SavedAccountsJsonKey].orEmpty()
        if (raw.isBlank()) emptyList()
        else runCatching { slotsJson.decodeFromString<List<SavedYouTubeSlot>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun saveCurrentAccountSlot(): Boolean {
        val prefs = context.dataStore.data.first()
        val cookie = prefs[InnerTubeCookieKey]?.takeIf { hasYouTubeAuthCookie(it) } ?: return false
        val name = prefs[AccountNameKey].orEmpty().ifBlank { "YouTube Account" }
        val email = prefs[AccountEmailKey].orEmpty()
        val id = (email.ifBlank { name } + "_" + prefs[PageIdKey].orEmpty()).trim('_')
        val newSlot = SavedYouTubeSlot(
            id = id,
            name = name,
            email = email,
            cookie = cookie,
            visitorData = prefs[VisitorDataKey].orEmpty(),
            dataSyncId = prefs[DataSyncIdKey].orEmpty(),
            authUser = prefs[AuthUserKey].orEmpty(),
            pageId = prefs[PageIdKey].orEmpty(),
            photoUrl = prefs[AccountPhotoUrlKey].orEmpty(),
        )
        context.dataStore.edit { p ->
            val current = runCatching {
                slotsJson.decodeFromString<List<SavedYouTubeSlot>>(p[SavedAccountsJsonKey].orEmpty())
            }.getOrDefault(emptyList())
            val next = (current.filterNot { it.id == id } + newSlot).takeLast(6)
            p[SavedAccountsJsonKey] = slotsJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(SavedYouTubeSlot.serializer()), next)
        }
        return true
    }

    suspend fun switchToAccountSlot(slot: SavedYouTubeSlot) {
        context.dataStore.edit { p ->
            p[InnerTubeCookieKey] = slot.cookie
            p[VisitorDataKey] = slot.visitorData
            p[DataSyncIdKey] = slot.dataSyncId
            p[AuthUserKey] = slot.authUser
            p[PageIdKey] = slot.pageId
            p[AccountNameKey] = slot.name
            p[AccountEmailKey] = slot.email
            p[AccountPhotoUrlKey] = slot.photoUrl
        }
        restoreYouTubeSession()
    }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }
}
