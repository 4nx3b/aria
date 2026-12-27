package com.aria.music.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aria.music.appicon.AppIconManager
import com.aria.music.appicon.AriaAppIcon
import com.aria.music.diagnostics.AriaCrashHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.R
import com.aria.music.constants.AiContentFilterKey
import com.aria.music.constants.AmoledDarkKey
import com.aria.music.constants.AppFont
import com.aria.music.constants.AppFontKey
import com.aria.music.constants.AriaUiPreset
import com.aria.music.constants.ArtworkPlayerThemeKey
import com.aria.music.constants.ArtworkScalePctKey
import com.aria.music.constants.AudioNormalizationKey
import com.aria.music.constants.AudioQuality
import com.aria.music.constants.AudioQualityKey
import com.aria.music.constants.AutoMixMode
import com.aria.music.constants.AutoMixModeKey
import com.aria.music.constants.AutoPlayRadioKey
import com.aria.music.constants.AutoSaveCrashLogsKey
import com.aria.music.constants.BitPerfectModeKey
import com.aria.music.constants.CanvasMotionEnabledKey
import com.aria.music.constants.CrossfadeSecondsKey
import com.aria.music.constants.CrossfeedPreset
import com.aria.music.constants.CrossfeedPresetKey
import com.aria.music.constants.CrossfeedSpeakerAngleKey
import com.aria.music.constants.DataSaverKey
import com.aria.music.constants.DeezerArlKey
import com.aria.music.constants.DynamicColorKey
import com.aria.music.constants.ExpressiveMotionKey
import com.aria.music.constants.FloatingBlurKey
import com.aria.music.constants.ForceTabletLayoutKey
import com.aria.music.constants.LyricsCenteredKey
import com.aria.music.constants.LyricsFontScaleKey
import com.aria.music.constants.LyricsInactiveBlurKey
import com.aria.music.constants.LyricsKeepScreenOnKey
import com.aria.music.constants.LyricsLineSpacingKey
import com.aria.music.constants.LyricsProviderId
import com.aria.music.constants.LyricsRomanizeKey
import com.aria.music.constants.LyricsTranslateApiKeyKey
import com.aria.music.constants.LyricsTranslateEndpointKey
import com.aria.music.constants.LyricsTranslateLangKey
import com.aria.music.constants.LyricsTranslateModelKey
import com.aria.music.constants.LyricsWordSweepKey
import com.aria.music.constants.MusixmatchTokenKey
import com.aria.music.constants.PaxSenixApiKeyKey
import com.aria.music.constants.PaxSenixEndpointKey
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.constants.PlayerBackdropStyleKey
import com.aria.music.constants.PlayerDoubleTapActionKey
import com.aria.music.constants.PlayerGestureAction
import com.aria.music.constants.PlayerStyle
import com.aria.music.constants.PlayerStyleKey
import com.aria.music.constants.ReportPlaysToYouTubeKey
import com.aria.music.constants.SeedColorKey
import com.aria.music.constants.SkipSilenceKey
import com.aria.music.constants.SofterLightKey
import com.aria.music.constants.SpectrumVisualizerKey
import com.aria.music.constants.SponsorBlockEnabledKey
import com.aria.music.constants.StreamBackend
import com.aria.music.constants.StreamBackendKey
import com.aria.music.constants.SwipeActionsEnabledKey
import com.aria.music.constants.ThemeMode
import com.aria.music.constants.ThemeModeKey
import com.aria.music.constants.UiPresetKey
import com.aria.music.constants.AudioSourceOrderKey
import com.aria.music.constants.DiscordTokenKey
import com.aria.music.constants.LastFmApiKeyKey
import com.aria.music.constants.LastFmApiSecretKey
import com.aria.music.constants.LastFmSessionKeyKey
import com.aria.music.constants.LastFmUsernameKey
import com.aria.music.constants.ListenBrainzTokenKey
import com.aria.music.constants.QobuzInstanceUrlKey
import com.aria.music.constants.RecognitionApiTokenKey
import com.aria.music.constants.RecognitionEndpointUrlKey
import com.aria.music.constants.SoundCloudClientIdKey
import com.aria.music.constants.SpotifyBearerTokenKey
import com.aria.music.constants.TelegramBotTokenKey
import com.aria.music.constants.TidalInstanceUrlKey
import com.aria.music.constants.UiScaleKey
import com.aria.music.constants.WebDavPasswordKey
import com.aria.music.constants.WebDavUrlKey
import com.aria.music.constants.WebDavUserKey
import com.aria.music.data.preferences.AriaPreferencesRepository
import com.aria.music.playback.CastHelper
import com.aria.music.recognition.RecognitionConfig
import com.aria.music.ui.screens.recognition.MusicRecognitionDialog
import com.aria.music.models.AccountProfile
import com.aria.music.models.AriaSettings
import com.aria.music.models.CuratedSeedPalette
import com.aria.music.models.MediaMetadata
import com.aria.music.lyrics.LyricsProbeResult
import com.aria.music.ui.components.AriaBrandEmblem
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.expressivePressScale
import com.aria.music.ui.components.groupedItemShape
import com.aria.music.ui.motion.ariaEntrance
import com.aria.music.youtube.PlaybackLogEntry

@Composable
fun SettingsScreen(
    settings: AriaSettings,
    account: AccountProfile,
    cacheUsageBytes: Long,
    audioCacheBytes: Long,
    imageCacheBytes: Long,
    playbackLogs: List<PlaybackLogEntry>,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onRotateGuestSession: () -> Unit,
    onUpdatePref: (androidx.datastore.preferences.core.Preferences.Key<Any>, Any) -> Unit,
    onMoveLyricsProvider: (LyricsProviderId, Int) -> Unit,
    onToggleLyricsProvider: (LyricsProviderId) -> Unit,
    currentTrack: MediaMetadata? = null,
    onProbeLyrics: suspend (MediaMetadata) -> List<LyricsProbeResult> = { emptyList() },
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onClearMediaCache: () -> Unit,
    onClearImageCache: () -> Unit,
    onClearHistory: () -> Unit,
    onClearLogs: () -> Unit,
    onExportDiagnostics: (String) -> Unit = {},
    onPickCrashLogFolder: () -> Unit = {},
    onResetCrashLogFolder: () -> Unit = {},
    onTestCrashLogSave: () -> Unit = {},
    onOpenAudioLab: () -> Unit = {},
    onOpenMixIt: () -> Unit = {},
    onOpenProfileSpaces: () -> Unit = {},
    onOpenStorageManager: () -> Unit = {},
    onImportCsvPlaylist: () -> Unit = {},
    onOpenRewrap: () -> Unit = {},
    onOpenDevSpace: () -> Unit = {},
    onOpenGestureStudio: () -> Unit = {},
    onOpenLanRemote: () -> Unit = {},
    onOpenDlnaScanner: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onOpenPresetPacks: () -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    savedAccounts: List<AriaPreferencesRepository.SavedYouTubeSlot> = emptyList(),
    onSaveAccountSlot: () -> Unit = {},
    onSwitchAccountSlot: (AriaPreferencesRepository.SavedYouTubeSlot) -> Unit = {},
    onOpenListenTogether: () -> Unit = {},
    onPickSafSyncFolder: () -> Unit = {},
    onUploadWebDav: (url: String, user: String, pass: String) -> Unit = { _, _, _ -> },
    onRestoreWebDav: (url: String, user: String, pass: String) -> Unit = { _, _, _ -> },
    onRecognitionMatchSearch: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var activeIcon by remember { mutableStateOf(AppIconManager.getCurrentIcon(context)) }
    var showIntegrationsDialog by remember { mutableStateOf(false) }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var showRecognitionDialog by remember { mutableStateOf(false) }
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> setPref(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        onUpdatePref(key as androidx.datastore.preferences.core.Preferences.Key<Any>, value)
    }

    var searchQuery by remember { mutableStateOf("") }
    var floatingActive by remember { mutableStateOf(com.aria.music.floating.FloatingLyricsService.isRunning) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var showLyricsTestDialog by remember { mutableStateOf(false) }
    var showLyricsTokensDialog by remember { mutableStateOf(false) }

    fun matches(vararg terms: String): Boolean {
        val q = searchQuery.trim().lowercase()
        return q.isEmpty() || terms.any { it.lowercase().contains(q) }
    }

    val preset = settings.uiPreset
    val showFontPicker = preset.lockedFont == null
    val showMotionToggle = preset.lockedExpressiveMotion == null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = bottomPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        item {
            Row(
                modifier = Modifier.ariaEntrance(0).fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }

        // Clean inline searchable settings bar (zero ambient gradient / zero animated border)
        item {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .ariaEntrance(1)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .height(48.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text("Search settings...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // DESIGN PRESET (controls layout, fonts, motion, player & chrome rules per preset)
        if (matches("preset", "design", "layout", "material", "expressive", "style", "theme", "ui")) {
            item { GroupHeader("Design Preset") }
            AriaUiPreset.entries.forEachIndexed { idx, candidate ->
                val selected = preset == candidate
                item(key = "preset_${candidate.name}") {
                    Surface(
                        shape = groupedItemShape(idx, AriaUiPreset.entries.size),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = {
                            setPref(UiPresetKey, candidate.name)
                            candidate.lockedFont?.let { setPref(AppFontKey, it.name) }
                            candidate.lockedExpressiveMotion?.let { setPref(ExpressiveMotionKey, it) }
                            setPref(DynamicColorKey, candidate.defaultDynamicColor)
                            setPref(FloatingBlurKey, candidate.defaultFloatingBlur)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    candidate.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    candidate.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (selected) {
                                Spacer(Modifier.width(12.dp))
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Selected preset",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }

        // ACCOUNT
        if (matches("account", "youtube", "sign in", "login", "guest", "visitor", "switch")) {
            item { GroupHeader("YouTube Music Account") }
            item {
                Surface(
                    shape = groupedItemShape(0, 3),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { if (!account.signedIn) onOpenSignIn() }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (account.signedIn && account.photoUrl.isNotBlank()) {
                            ArtImage(account.photoUrl, account.name, shape = CircleShape, modifier = Modifier.size(48.dp))
                        } else {
                            Box(
                                modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (account.signedIn) account.name.ifBlank { "YouTube Music Account" } else "Not signed in",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                if (account.signedIn) listOfNotNull(account.channelHandle.ifBlank { null }, account.email.ifBlank { null }).joinToString(" · ").ifBlank { "Connected to YouTube Music" }
                                else "Tap to sign in securely with Google",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (account.signedIn) {
                            IconButton(onClick = onSignOut) {
                                Icon(Icons.Rounded.Logout, contentDescription = "Sign out", tint = MaterialTheme.colorScheme.error)
                            }
                        } else {
                            Button(onClick = onOpenSignIn, shape = CircleShape) { Text("Sign in") }
                        }
                    }
                }
            }
            item {
                SettingsActionRow(
                    title = "Rotate guest session",
                    subtitle = "Refresh visitorData if playback hits bot checks",
                    index = 1,
                    count = 3,
                    icon = Icons.Rounded.Refresh,
                    onClick = onRotateGuestSession,
                )
            }
            item {
                Surface(
                    shape = groupedItemShape(2, 3),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Quick account switcher (${savedAccounts.size})", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = onSaveAccountSlot, enabled = account.signedIn) { Text("Save current") }
                        }
                        if (savedAccounts.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(savedAccounts, key = { it.id }) { slot ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        onClick = { onSwitchAccountSlot(slot) },
                                    ) {
                                        Text(slot.name, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // APPEARANCE (preset-aware: locks font & expressive motion in Material 3 Expressive)
        if (matches("theme", "appearance", "color", "amoled", "blur", "backdrop", "mesh", "palette", "swipe", "artwork", "size", "thumbnail", "scale", "icon", "gesture", "font", "motion")) {
            val appCount = 15 + (if (showFontPicker) 1 else 0) + (if (showMotionToggle) 1 else 0)
            var appIdx = 0
            item { GroupHeader("Appearance · ${preset.label}") }
            if (showFontPicker) {
                val i = appIdx++
                item {
                    Surface(
                        shape = groupedItemShape(i, appCount),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Font family", style = MaterialTheme.typography.titleSmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AppFont.entries) { font ->
                                    val selected = settings.appFont == font
                                    Surface(
                                        shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                        onClick = { setPref(AppFontKey, font.name) },
                                    ) {
                                        Text(
                                            font.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val iBackdrop = appIdx++
            item {
                Surface(
                    shape = groupedItemShape(iBackdrop, appCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Now Playing backdrop", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PlayerBackdropStyle.entries) { style ->
                                val selected = settings.playerBackdropStyle == style
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { setPref(PlayerBackdropStyleKey, style.name) },
                                ) {
                                    Text(
                                        style.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val iTheme = appIdx++
            item {
                Surface(
                    shape = groupedItemShape(iTheme, appCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Theme mode", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = settings.themeMode == mode
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { setPref(ThemeModeKey, mode.name) },
                                ) {
                                    Text(mode.name.lowercase().replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                                }
                            }
                        }
                    }
                }
            }
            val iDyn = appIdx++
            item { SettingsSwitchRow("Dynamic wallpaper colors", "Use Material You palette on Android 12+", settings.dynamicColor, iDyn, appCount) { setPref(DynamicColorKey, it) } }
            val iSeed = appIdx++
            item {
                Surface(
                    shape = groupedItemShape(iSeed, appCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Curated seed palette", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(CuratedSeedPalette.all, key = { it.name }) { pal ->
                                val selected = settings.seedColorArgb == pal.colorArgb && !settings.dynamicColor
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(pal.colorArgb))
                                        .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                        .clickable {
                                            setPref(DynamicColorKey, false)
                                            setPref(SeedColorKey, pal.colorArgb)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            val iAmoled = appIdx++
            item { SettingsSwitchRow("AMOLED pure black", "True black surfaces in dark mode", settings.amoledDark, iAmoled, appCount) { setPref(AmoledDarkKey, it) } }
            val iSoft = appIdx++
            item { SettingsSwitchRow("Softer light background", "Subtle tinted surfaces in light mode", settings.softerLight, iSoft, appCount) { setPref(SofterLightKey, it) } }
            val iArtTheme = appIdx++
            item { SettingsSwitchRow("Artwork player theme", "Tint Now Playing to match album cover", settings.artworkPlayerTheme, iArtTheme, appCount) { setPref(ArtworkPlayerThemeKey, it) } }
            val iBlur = appIdx++
            item { SettingsSwitchRow("Frosted floating chrome", "Translucent floating bar & mini player", settings.floatingBlur, iBlur, appCount) { setPref(FloatingBlurKey, it) } }
            if (showMotionToggle) {
                val iMot = appIdx++
                item { SettingsSwitchRow("Expressive motion & springs", "Wavy seek bar, button squish, morphing shapes", settings.expressiveMotion, iMot, appCount) { setPref(ExpressiveMotionKey, it) } }
            }
            val iSwipe = appIdx++
            item { SettingsSwitchRow("Swipe track actions", "Swipe right for Play Next, left to Like", settings.swipeActionsEnabled, iSwipe, appCount) { setPref(SwipeActionsEnabledKey, it) } }
            val iStyle = appIdx++
            item {
                Surface(
                    shape = groupedItemShape(iStyle, appCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Now Playing artwork style", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PlayerStyle.entries) { style ->
                                val selected = settings.playerStyle == style
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { setPref(PlayerStyleKey, style.name) },
                                ) {
                                    Text(style.label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
            }
            val iArtSize = appIdx++
            item {
                Surface(
                    shape = groupedItemShape(iArtSize, appCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Artwork thumbnail size (${settings.artworkScalePct}%)",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            )
                            if (settings.artworkScalePct != 100) {
                                TextButton(onClick = { setPref(ArtworkScalePctKey, 100) }) { Text("Reset") }
                            }
                        }
                        Slider(
                            value = settings.artworkScalePct.toFloat(),
                            onValueChange = { setPref(ArtworkScalePctKey, it.toInt()) },
                            valueRange = 65f..110f,
                        )
                    }
                }
            }
            val iCanvas = appIdx++
            item { SettingsSwitchRow("Canvas motion artwork", "Gentle looping GPU Ken Burns drift while playing", settings.canvasMotionEnabled, iCanvas, appCount) { setPref(CanvasMotionEnabledKey, it) } }
            val iTap = appIdx++
            item {
                Surface(
                    shape = groupedItemShape(iTap, appCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Double-tap artwork gesture", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PlayerGestureAction.entries) { act ->
                                val selected = settings.playerDoubleTapAction == act
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { setPref(PlayerDoubleTapActionKey, act.name) },
                                ) {
                                    Text(act.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
            }
            val iScale = appIdx++
            item {
                Surface(
                    shape = groupedItemShape(iScale, appCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Interface scale (${String.format("%.2fx", settings.uiScale)})", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
                        Slider(
                            value = settings.uiScale,
                            onValueChange = { setPref(UiScaleKey, it) },
                            valueRange = 0.85f..1.25f,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Force two-pane player layout", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = settings.forceTabletLayout, onCheckedChange = { setPref(ForceTabletLayoutKey, it) })
                        }
                    }
                }
            }
            val iIcon = appIdx++
            item {
                Surface(
                    shape = groupedItemShape(iIcon, appCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("App icon style", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AriaAppIcon.entries) { icon ->
                                val selected = activeIcon == icon
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = {
                                        activeIcon = icon
                                        AppIconManager.applyIcon(context, icon)
                                    },
                                ) {
                                    Text(icon.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // PLAYBACK
        if (matches("playback", "audio", "lab", "autoeq", "peq", "parametric", "8d", "tube", "compressor", "device", "quality", "stream", "backend", "innertubex", "data saver", "normalization", "silence", "radio", "report", "crossfade", "automix", "bit-perfect", "bitperfect", "crossfeed", "bs2b", "sponsorblock", "skip", "visualizer", "fft", "spectrum", "reverb")) {
            item { GroupHeader("Playback & Audio DSP") }
            item {
                SettingsActionRow(
                    title = "Pro Audio Lab (Rust DSP)",
                    subtitle = "Parametric EQ / AutoEQ, 8D Orbit, Tube Warmth, Compressor, Live Meters & Device Profiles",
                    index = 0,
                    count = 15,
                    icon = Icons.Rounded.GraphicEq,
                    onClick = onOpenAudioLab,
                )
            }
            item {
                Surface(
                    shape = groupedItemShape(1, 15),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Audio quality", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(AudioQuality.LOW, AudioQuality.MEDIUM, AudioQuality.HIGH, AudioQuality.AUTO).forEach { q ->
                                val selected = settings.audioQuality == q
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { setPref(AudioQualityKey, q.name) },
                                ) {
                                    Text(q.name.lowercase().replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    shape = groupedItemShape(2, 15),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Stream resolver backend", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                StreamBackend.INNERTUBEX to "InnerTubeX + Fallback",
                                StreamBackend.DIRECT_FALLBACK to "Direct Multi-Client",
                            ).forEach { (b, label) ->
                                val selected = settings.streamBackend == b
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { setPref(StreamBackendKey, b.name) },
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
            }
            item {
                SettingsSwitchRow(
                    title = "Bit-Perfect mode",
                    subtitle = "Pure bypass: disables EQ, crossfeed, reverb, normalization, skip silence & AutoMix",
                    checked = settings.bitPerfectMode,
                    index = 3,
                    count = 15,
                ) { setPref(BitPerfectModeKey, it) }
            }
            item {
                Surface(
                    shape = groupedItemShape(4, 15),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("BS.2B Crossfeed (${settings.crossfeedPreset.subtitle})", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CrossfeedPreset.entries, key = { it.name }) { preset ->
                                val selected = !settings.bitPerfectMode && settings.crossfeedPreset == preset
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { setPref(CrossfeedPresetKey, preset.name) },
                                ) {
                                    Text(preset.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                        }
                        if (!settings.bitPerfectMode && settings.crossfeedPreset == CrossfeedPreset.SPEAKER) {
                            Text("Virtual speaker angle: ${settings.crossfeedSpeakerAngle}°", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                            Slider(
                                value = settings.crossfeedSpeakerAngle.toFloat(),
                                onValueChange = { setPref(CrossfeedSpeakerAngleKey, it.toInt()) },
                                valueRange = 30f..180f,
                            )
                        }
                    }
                }
            }
            item {
                Surface(
                    shape = groupedItemShape(5, 15),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("AutoMix transitions", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AutoMixMode.entries.forEach { mode ->
                                val selected = !settings.bitPerfectMode && settings.autoMixMode == mode
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { setPref(AutoMixModeKey, mode.name) },
                                ) {
                                    Text(mode.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                                }
                            }
                        }
                        Text(
                            if (settings.crossfadeSeconds == 0) "Duration: Off" else "Duration: ${settings.crossfadeSeconds}s",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        )
                        Slider(
                            value = settings.crossfadeSeconds.toFloat(),
                            onValueChange = { setPref(CrossfadeSecondsKey, it.toInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                            enabled = !settings.bitPerfectMode,
                        )
                    }
                }
            }
            item { SettingsSwitchRow("SponsorBlock auto-skip", "Skip non-music intros, outros & breaks in videos", settings.sponsorBlockEnabled, 6, 15) { setPref(SponsorBlockEnabledKey, it) } }
            item { SettingsSwitchRow("Rust FFT spectrum visualizer", "Show live audio bars inside Equalizer & FX", settings.spectrumVisualizerEnabled, 7, 15) { setPref(SpectrumVisualizerKey, it) } }
            item { SettingsSwitchRow("Data saver on metered networks", "Prefer lower-bitrate Opus streams on cellular", settings.dataSaver, 8, 15) { setPref(DataSaverKey, it) } }
            item { SettingsSwitchRow("Audio normalization", "Balance loudness via loudnessDb / ReplayGain tags", settings.audioNormalization, 9, 15) { setPref(AudioNormalizationKey, it) } }
            item { SettingsSwitchRow("Skip silence", "Automatically trim quiet gaps", settings.skipSilence, 10, 15) { setPref(SkipSilenceKey, it) } }
            item { SettingsSwitchRow("Autoplay radio", "Keep playing similar songs when queue ends", settings.autoPlayRadio, 11, 15) { setPref(AutoPlayRadioKey, it) } }
            item { SettingsSwitchRow("Report plays to YouTube", "Sync watch history when signed in", settings.reportPlaysToYouTube, 12, 15) { setPref(ReportPlaysToYouTubeKey, it) } }
            item { SettingsSwitchRow("Hide AI & low-effort tracks", "Filter sped-up, slowed, nightcore, karaoke & AI covers", settings.aiContentFilter, 13, 15) { setPref(AiContentFilterKey, it) } }
            item {
                Surface(
                    shape = groupedItemShape(14, 15),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Conflict matrix: enabling Bit-Perfect automatically clears DSP & transition settings; enabling EQ, Crossfeed, Normalization, Skip Silence, or AutoMix exits Bit-Perfect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        // LYRICS
        if (matches("lyrics", "word", "lrclib", "lrcred", "netease", "betterlyrics", "kugou", "youly", "unison", "paxsenix", "deezer", "musixmatch", "simpmusic", "romanize", "translate", "captions", "awake", "provider", "size", "test", "probe", "floating", "overlay", "blur", "center", "spacing")) {
            item { GroupHeader("Lyrics, Romanization & Translation") }
            item { SettingsSwitchRow("Word-by-word highlight sweep", "Smooth word timing when provider supports it", settings.lyricsWordSweep, 0, 10) { setPref(LyricsWordSweepKey, it) } }
            item { SettingsSwitchRow("Offline romanization", "Transliterate Japanese, Korean, Cyrillic, Greek & Hindi", settings.lyricsRomanize, 1, 10) { setPref(LyricsRomanizeKey, it) } }
            item { SettingsSwitchRow("Keep screen awake on lyrics", "Prevent dimming while reading synced lyrics", settings.lyricsKeepScreenOn, 2, 10) { setPref(LyricsKeepScreenOnKey, it) } }
            item { SettingsSwitchRow("Center-align lyrics", "Center lines horizontally instead of left-aligned", settings.lyricsCentered, 3, 10) { setPref(LyricsCenteredKey, it) } }
            item { SettingsSwitchRow("Soft blur inactive lines", "GPU blur on non-active lines (Android 12+)", settings.lyricsInactiveBlur, 4, 10) { setPref(LyricsInactiveBlurKey, it) } }
            item {
                Surface(
                    shape = groupedItemShape(5, 10),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Lyrics text size (${String.format("%.1fx", settings.lyricsFontScale)})", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = settings.lyricsFontScale,
                            onValueChange = { setPref(LyricsFontScaleKey, it) },
                            valueRange = 0.8f..1.4f,
                        )
                        Text("Line spacing (${String.format("%.2fx", settings.lyricsLineSpacing)})", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = settings.lyricsLineSpacing,
                            onValueChange = { setPref(LyricsLineSpacingKey, it) },
                            valueRange = 1.0f..1.8f,
                        )
                    }
                }
            }
            item {
                SettingsSwitchRow(
                    title = "Floating lyrics pill overlay",
                    subtitle = if (com.aria.music.floating.FloatingLyricsService.canDrawOverlays(context)) {
                        "Draggable mini lyric capsule over other apps"
                    } else {
                        "Tap to grant 'Display over other apps' permission"
                    },
                    checked = floatingActive,
                    index = 6,
                    count = 10,
                ) { enable ->
                    if (!enable) {
                        com.aria.music.floating.FloatingLyricsService.stop(context)
                        floatingActive = false
                    } else if (com.aria.music.floating.FloatingLyricsService.canDrawOverlays(context)) {
                        com.aria.music.floating.FloatingLyricsService.start(context)
                        floatingActive = true
                    } else {
                        val intent = android.content.Intent(
                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:${context.packageName}"),
                        )
                        runCatching { context.startActivity(intent) }
                    }
                }
            }
            item {
                SettingsActionRow(
                    title = "Test all lyrics providers (12)",
                    subtitle = "Probe BetterLyrics, SimpMusic, YouLyPlus, LRCLib, LrcRed, NetEase, KuGou & more",
                    index = 7,
                    count = 10,
                    icon = Icons.Rounded.Search,
                    onClick = { showLyricsTestDialog = true },
                )
            }
            item {
                SettingsActionRow(
                    title = "Translation & provider tokens",
                    subtitle = "Language (${settings.lyricsTranslateLang}), AI endpoint, PaxSenix, Deezer ARL & Musixmatch",
                    index = 8,
                    count = 10,
                    icon = Icons.Rounded.Info,
                    onClick = { showLyricsTokensDialog = true },
                )
            }
            item { GroupHeader("Lyrics Provider Priority") }
            settings.lyricsProviderOrder.forEachIndexed { idx, provider ->
                val enabled = provider !in settings.disabledLyricsProviders
                item(key = "lp_${provider.name}") {
                    Surface(
                        shape = groupedItemShape(idx, settings.lyricsProviderOrder.size),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${idx + 1}. ${provider.displayName}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onMoveLyricsProvider(provider, -1) }, enabled = idx > 0, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { onMoveLyricsProvider(provider, 1) }, enabled = idx < settings.lyricsProviderOrder.lastIndex, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                            }
                            Switch(checked = enabled, onCheckedChange = { onToggleLyricsProvider(provider) })
                        }
                    }
                }
            }
        }

        // BACKUP, STORAGE & DIAGNOSTICS
        if (matches("backup", "restore", "export", "import", "json", "csv", "mixit", "profile", "space", "pin", "storage", "cache", "history", "log", "diagnostics", "crash", "downloads", "folder")) {
            val hasCustomCrashFolder = settings.crashLogFolderUri.isNotBlank()
            val diagCount = if (hasCustomCrashFolder) 16 else 15
            val crashFolderSubtitle = buildString {
                append(settings.crashLogFolderLabel.ifBlank { "Downloads/${AriaCrashHandler.DEFAULT_SUBFOLDER} (default)" })
                AriaCrashHandler.getLastSavedLocation(context)?.let { append("\nLast saved: $it") }
            }
            item { GroupHeader("Backup, Storage & Diagnostics") }
            item {
                val total = cacheUsageBytes.coerceAtLeast(1L)
                val audioFrac = (audioCacheBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                val imgFrac = (imageCacheBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                Surface(
                    shape = groupedItemShape(0, diagCount),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Storage usage", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(String.format("%.1f MB", cacheUsageBytes / (1024.0 * 1024.0)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            if (audioFrac > 0.01f) Box(Modifier.weight(audioFrac).fillMaxSize().background(MaterialTheme.colorScheme.primary))
                            if (imgFrac > 0.01f) Box(Modifier.weight(imgFrac).fillMaxSize().background(MaterialTheme.colorScheme.tertiary))
                            val rem = (1f - audioFrac - imgFrac).coerceAtLeast(0.01f)
                            if (rem > 0.02f) Box(Modifier.weight(rem).fillMaxSize())
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(String.format("Audio %.1f MB", audioCacheBytes / (1024.0 * 1024.0)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(String.format("Artwork %.1f MB", imageCacheBytes / (1024.0 * 1024.0)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { SettingsActionRow("Export library backup", "Save likes, playlists, albums & pins as JSON", 1, diagCount, Icons.Rounded.Upload, onExportBackup) }
            item { SettingsActionRow("Restore library backup", "Import an Aria JSON backup file", 2, diagCount, Icons.Rounded.Download, onImportBackup) }
            item { SettingsActionRow("Manage cached tracks & export", "Inspect individual files & export to Downloads/AriaMusic", 3, diagCount, Icons.Rounded.Storage, onOpenStorageManager) }
            item { SettingsActionRow("Import CSV playlist (Spotify/Exportify)", "Match CSV tracks onto YouTube Music locally", 4, diagCount, Icons.Rounded.Upload, onImportCsvPlaylist) }
            item { SettingsActionRow("MixIt Smart Queue Builder", "Generate smart DJ queues from your library & vibes", 5, diagCount, Icons.Rounded.Refresh, onOpenMixIt) }
            item { SettingsActionRow("Profile Spaces (PIN lock)", "Switch local user spaces with custom accent colors", 6, diagCount, Icons.Rounded.Person, onOpenProfileSpaces) }
            item { SettingsActionRow("Clear audio cache", "Remove cached offline streams", 7, diagCount, Icons.Rounded.Storage, onClearMediaCache) }
            item { SettingsActionRow("Clear artwork cache", "Remove cached album covers", 8, diagCount, Icons.Rounded.DeleteSweep, onClearImageCache) }
            item { SettingsActionRow("Clear listening history", "Reset Room stats & Rewind data", 9, diagCount, Icons.Rounded.DeleteSweep, onClearHistory) }
            item { SettingsActionRow("Playback diagnostics log", "${playbackLogs.size} events captured", 10, diagCount, Icons.Rounded.BugReport) { showLogsDialog = true } }
            item {
                SettingsSwitchRow(
                    title = "Auto-save crash logs",
                    subtitle = "Automatically write crash stack traces when Aria crashes",
                    checked = settings.autoSaveCrashLogs,
                    index = 11,
                    count = diagCount,
                ) { setPref(AutoSaveCrashLogsKey, it) }
            }
            item {
                SettingsActionRow(
                    title = "Crash log folder",
                    subtitle = crashFolderSubtitle,
                    index = 12,
                    count = diagCount,
                    icon = Icons.Rounded.Download,
                    onClick = onPickCrashLogFolder,
                )
            }
            if (hasCustomCrashFolder) {
                item {
                    SettingsActionRow(
                        title = "Reset crash log folder",
                        subtitle = "Switch back to Downloads/${AriaCrashHandler.DEFAULT_SUBFOLDER}",
                        index = 13,
                        count = diagCount,
                        icon = Icons.Rounded.Refresh,
                        onClick = onResetCrashLogFolder,
                    )
                }
            }
            item {
                SettingsActionRow(
                    title = "Test crash-log save",
                    subtitle = "Write a small test file now to confirm folder access",
                    index = if (hasCustomCrashFolder) 14 else 13,
                    count = diagCount,
                    icon = Icons.Rounded.Check,
                    onClick = onTestCrashLogSave,
                )
            }
            item {
                SettingsActionRow(
                    title = "Export crash & diagnostics bundle",
                    subtitle = if (AriaCrashHandler.readLatestCrash(context) != null) "Crash report available · Tap to export" else "System info + recent playback logs",
                    index = if (hasCustomCrashFolder) 15 else 14,
                    count = diagCount,
                    icon = Icons.Rounded.Upload,
                ) {
                    onExportDiagnostics(AriaCrashHandler.buildDiagnosticsBundle(context))
                }
            }
        }

        // SOCIAL, MULTI-SOURCE, RECOGNITION & CAST (ArchiveTune Waves 5 & 6 + Sora Waves 5 & 6)
        if (matches("lastfm", "listenbrainz", "discord", "scrobble", "webdav", "cloud", "sync", "listen together", "room", "jiosaavn", "deezer", "soundcloud", "qobuz", "tidal", "spotify", "telegram", "source", "recognition", "shazam", "cast", "lan", "remote", "dlna", "upnp", "rewrap", "recap", "gesture", "dev", "update", "changelog", "preset", "pack", "tv", "crossmix")) {
            item { GroupHeader("Social, Sync, Cast & Tools") }
            item { SettingsActionRow("Scrobbling, Discord & Cloud Sync", "Last.fm, ListenBrainz, Discord RPC, SAF folder & WebDAV", 0, 13, Icons.Rounded.Backup) { showIntegrationsDialog = true } }
            item { SettingsActionRow("Listen Together", "WebSocket room sync, chat & moderation", 1, 13, Icons.Rounded.Person, onOpenListenTogether) }
            item { SettingsActionRow("Audio Sources & Instance Health", "Priority router, JioSaavn, Deezer, SC, Qobuz, Tidal, Spotify & Telegram", 2, 13, Icons.Rounded.Search) { showSourcesDialog = true } }
            item { SettingsActionRow("Identify music (Mic)", "5s acoustic capture via configurable AudD/ACRCloud endpoint", 3, 13, Icons.Rounded.Refresh) { showRecognitionDialog = true } }
            item { SettingsActionRow("Cast / Wireless output", "Open Android Cast & wireless display settings", 4, 13, Icons.Rounded.Info) { CastHelper.openCastSettings(context) } }
            item { SettingsActionRow("LAN Remote Control Server", "PIN-protected Wi-Fi browser controller for phone/TV/PC", 5, 13, Icons.Rounded.Refresh, onOpenLanRemote) }
            item { SettingsActionRow("DLNA / Local Receivers (FOSS)", "Scan Wi-Fi via SSDP multicast (no Play Services)", 6, 13, Icons.Rounded.Search, onOpenDlnaScanner) }
            item { SettingsActionRow("Aria Rewrap (Story Recap)", "Swipeable recap slides + shareable receipt PNG", 7, 13, Icons.Rounded.Check, onOpenRewrap) }
            item { SettingsActionRow("Gesture Studio (Live Preview)", "Test & customize double-tap & swipe track gestures", 8, 13, Icons.Rounded.Info, onOpenGestureStudio) }
            item { SettingsActionRow("Theme & DSP Preset Packs", "Import/export safe JSON appearance & EQ bundles", 9, 13, Icons.Rounded.Upload, onOpenPresetPacks) }
            item { SettingsActionRow("Developer Space & Perf Monitor", "Live JVM/native heap, Rust status & InnerTube probe", 10, 13, Icons.Rounded.BugReport, onOpenDevSpace) }
            item { SettingsActionRow("Check for updates & changelog", "Query GitHub Releases for newer signed Aria builds", 11, 13, Icons.Rounded.Download, onCheckUpdates) }
            item { SettingsSwitchRow("TV / D-Pad wide focus mode", "Force wide two-pane layout for Android TV boxes", settings.tvFocusMode, 12, 13) { setPref(com.aria.music.constants.TvFocusModeKey, it) } }
        }

        // ABOUT
        if (matches("about", "aria", "license", "credits", "mochy", "mornye", "archivetune", "sora")) {
            item { GroupHeader("About Aria") }
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AriaBrandEmblem(modifier = Modifier.size(30.dp), breathing = true)
                            Text("Aria · GPL-3.0", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            stringResource(R.string.about_credits_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onReplayOnboarding) {
                            Text("Replay welcome onboarding")
                        }
                    }
                }
            }
        }
    }

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { Text("Playback diagnostics") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (playbackLogs.isEmpty()) {
                        item { Text("No playback events logged yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(playbackLogs.reversed()) { entry ->
                            Text(
                                "[${entry.timestamp}] ${entry.level}: ${entry.message}${entry.details?.let { "\n  $it" }.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLogsDialog = false }) { Text("Close") } },
            dismissButton = { TextButton(onClick = onClearLogs) { Text("Clear") } },
        )
    }

    if (showLyricsTestDialog) {
        LyricsTestDialog(
            currentTrack = currentTrack,
            onProbe = onProbeLyrics,
            onDismiss = { showLyricsTestDialog = false },
        )
    }

    if (showLyricsTokensDialog) {
        var lang by remember { mutableStateOf(settings.lyricsTranslateLang) }
        var aiEndpoint by remember { mutableStateOf(settings.lyricsTranslateEndpoint) }
        var aiKey by remember { mutableStateOf(settings.lyricsTranslateApiKey) }
        var aiModel by remember { mutableStateOf(settings.lyricsTranslateModel) }
        var paxEndpoint by remember { mutableStateOf(settings.paxsenixEndpoint) }
        var paxKey by remember { mutableStateOf(settings.paxsenixApiKey) }
        var deezerArl by remember { mutableStateOf(settings.deezerArl) }
        var mxmToken by remember { mutableStateOf(settings.musixmatchToken) }

        AlertDialog(
            onDismissRequest = { showLyricsTokensDialog = false },
            title = { Text("Lyrics & Translation Config") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(340.dp)) {
                    item { OutlinedTextField(lang, { lang = it }, label = { Text("Target language (e.g. en, es, ja)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(aiEndpoint, { aiEndpoint = it }, label = { Text("AI translate base URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(aiKey, { aiKey = it }, label = { Text("AI API key (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(aiModel, { aiModel = it }, label = { Text("AI model (default gpt-4o-mini)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(paxEndpoint, { paxEndpoint = it }, label = { Text("Unison / PaxSenix endpoint") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(paxKey, { paxKey = it }, label = { Text("PaxSenix API key (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(deezerArl, { deezerArl = it }, label = { Text("Deezer ARL cookie (required for Deezer)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(mxmToken, { mxmToken = it }, label = { Text("Musixmatch user token (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        setPref(LyricsTranslateLangKey, lang.trim().ifBlank { "en" })
                        setPref(LyricsTranslateEndpointKey, aiEndpoint.trim())
                        setPref(LyricsTranslateApiKeyKey, aiKey.trim())
                        setPref(LyricsTranslateModelKey, aiModel.trim().ifBlank { "gpt-4o-mini" })
                        setPref(PaxSenixEndpointKey, paxEndpoint.trim().ifBlank { "https://lyrics.paxsenix.org" })
                        setPref(PaxSenixApiKeyKey, paxKey.trim())
                        setPref(DeezerArlKey, deezerArl.trim())
                        setPref(MusixmatchTokenKey, mxmToken.trim())
                        showLyricsTokensDialog = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showLyricsTokensDialog = false }) { Text("Cancel") } },
        )
    }

    if (showIntegrationsDialog) {
        IntegrationsDialog(
            settings = settings,
            onSave = { lk, ls, lu, lsk, lb, dt, wu, wus, wp ->
                setPref(LastFmApiKeyKey, lk)
                setPref(LastFmApiSecretKey, ls)
                setPref(LastFmUsernameKey, lu)
                setPref(LastFmSessionKeyKey, lsk)
                setPref(ListenBrainzTokenKey, lb)
                setPref(DiscordTokenKey, dt)
                setPref(WebDavUrlKey, wu)
                setPref(WebDavUserKey, wus)
                setPref(WebDavPasswordKey, wp)
            },
            onPickSafFolder = onPickSafSyncFolder,
            onUploadWebDavNow = onUploadWebDav,
            onRestoreWebDavNow = onRestoreWebDav,
            onDismiss = { showIntegrationsDialog = false },
        )
    }

    if (showSourcesDialog) {
        SourcesDialog(
            settings = settings,
            onSave = { orderCsv, sc, qb, td, sp, tg, re, rt ->
                setPref(AudioSourceOrderKey, orderCsv)
                setPref(SoundCloudClientIdKey, sc)
                setPref(QobuzInstanceUrlKey, qb)
                setPref(TidalInstanceUrlKey, td)
                setPref(SpotifyBearerTokenKey, sp)
                setPref(TelegramBotTokenKey, tg)
                setPref(RecognitionEndpointUrlKey, re)
                setPref(RecognitionApiTokenKey, rt)
            },
            onDismiss = { showSourcesDialog = false },
        )
    }

    if (showRecognitionDialog) {
        MusicRecognitionDialog(
            config = RecognitionConfig(settings.recognitionEndpointUrl, settings.recognitionApiToken),
            onMatchFound = { match ->
                onRecognitionMatchSearch("${match.title} ${match.artist}")
            },
            onDismiss = { showRecognitionDialog = false },
        )
    }
}

@Composable
private fun GroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    index: Int,
    count: Int,
    onCheckedChange: (Boolean) -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    Surface(
        shape = groupedItemShape(index, count),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = { onCheckedChange(!checked) },
        interactionSource = src,
        modifier = Modifier.fillMaxWidth().expressivePressScale(0.985f, src),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    index: Int,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    Surface(
        shape = groupedItemShape(index, count),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = onClick,
        interactionSource = src,
        modifier = Modifier.fillMaxWidth().expressivePressScale(0.985f, src),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
