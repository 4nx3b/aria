package com.aria.music.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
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
import com.aria.music.models.AriaSettings
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ExpressiveFloatingNavBar
import com.aria.music.ui.components.ExpressiveMiniPlayer
import com.aria.music.ui.components.M3EConnectedChoiceGroup
import com.aria.music.ui.components.NavDestinationItem
import com.aria.music.ui.components.groupedItemShape
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Real-time Navigation Bar & Mini Player Studio rendered directly in Settings
 * with interactive live preview (clickable tabs + live play/pause preview).
 * Every slider & toggle updates both the preview and live app chrome smoothly.
 * Clean solid tonal surface — zero gradients, zero animated borders.
 */
@Composable
internal fun ChromeLiveStudioSection(
    settings: AriaSettings,
    currentTrack: MediaMetadata?,
    onSetPref: (Preferences.Key<Any>, Any) -> Unit,
) {
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> set(key: Preferences.Key<T>, value: T) {
        onSetPref(key as Preferences.Key<Any>, value)
    }

    val previewItems = remember {
        listOf(
            NavDestinationItem("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            NavDestinationItem("search", "Search", Icons.Rounded.Search, Icons.Outlined.Search),
            NavDestinationItem("library", "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
        )
    }
    var previewRoute by remember { mutableStateOf("home") }
    var previewPlaying by remember { mutableStateOf(true) }
    val previewPos = remember { MutableStateFlow(84_000L) }
    val previewDur = remember { MutableStateFlow(196_000L) }
    val sampleTrack = remember(currentTrack) {
        currentTrack ?: MediaMetadata(
            id = "aria_preview",
            title = "Midnight Horizon",
            artists = listOf(MediaMetadata.Artist(null, "Aria Studio")),
            duration = 196,
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        // 1. Interactive Live Preview Card
        Surface(
            shape = groupedItemShape(0, 3),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Live preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Tap tabs or play below — changes apply live", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(
                        onClick = {
                            set(NavBarStyleKey, NavBarStyle.ADAPTIVE.name)
                            set(NavBarHeightDpKey, 66)
                            set(NavBarCornerPctKey, 100)
                            set(NavBarHorizontalPaddingDpKey, 14)
                            set(NavBarBottomMarginDpKey, 10)
                            set(MiniPlayerHeightDpKey, 64)
                            set(MiniPlayerCornerDpKey, 26)
                            set(MiniPlayerArtCornerDpKey, 14)
                            set(MiniPlayerHorizontalPaddingDpKey, 12)
                            set(MiniPlayerGapDpKey, 8)
                            set(MiniPlayerShowProgressKey, true)
                            set(MiniPlayerWavyProgressKey, true)
                            set(MiniPlayerShowPrevNextKey, false)
                            set(MiniPlayerShowLiveBarsKey, true)
                        },
                    ) { Text("Reset") }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .padding(
                            top = 14.dp,
                            bottom = settings.navBarBottomMarginDp.coerceIn(4, 28).dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(settings.miniPlayerGapDp.coerceIn(2, 20).dp),
                ) {
                    ExpressiveMiniPlayer(
                        track = sampleTrack,
                        playing = previewPlaying,
                        buffering = false,
                        positionMsFlow = previewPos,
                        durationMsFlow = previewDur,
                        blurEnabled = settings.floatingBlur,
                        heightDp = settings.miniPlayerHeightDp,
                        cornerDp = settings.miniPlayerCornerDp,
                        artCornerDp = settings.miniPlayerArtCornerDp,
                        showProgress = settings.miniPlayerShowProgress,
                        wavyProgress = settings.miniPlayerWavyProgress,
                        showPrevNext = settings.miniPlayerShowPrevNext,
                        showLiveBars = settings.miniPlayerShowLiveBars,
                        onOpenPlayer = {},
                        onTogglePlay = { previewPlaying = !previewPlaying },
                        onNext = {},
                        onPrevious = {},
                        modifier = Modifier.padding(horizontal = settings.miniPlayerHorizontalPaddingDp.coerceIn(4, 28).dp),
                    )
                    ExpressiveFloatingNavBar(
                        items = previewItems,
                        selectedRoute = previewRoute,
                        blurEnabled = settings.floatingBlur,
                        style = settings.navBarStyle,
                        heightDp = settings.navBarHeightDp,
                        cornerPct = settings.navBarCornerPct,
                        onSelect = { previewRoute = it },
                        modifier = Modifier.padding(horizontal = settings.navBarHorizontalPaddingDp.coerceIn(4, 36).dp),
                    )
                }
            }
        }

        // 2. Navigation Bar Controls
        Surface(
            shape = groupedItemShape(1, 3),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Navigation bar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                M3EConnectedChoiceGroup(
                    options = NavBarStyle.entries,
                    selected = settings.navBarStyle,
                    label = { it.label },
                    onSelect = { set(NavBarStyleKey, it.name) },
                )
                StudioIntSlider("Bar height", "${settings.navBarHeightDp} dp", settings.navBarHeightDp, 52..82) { set(NavBarHeightDpKey, it) }
                StudioIntSlider("Corner roundness", "${settings.navBarCornerPct}%", settings.navBarCornerPct, 20..100) { set(NavBarCornerPctKey, it) }
                StudioIntSlider("Side margin", "${settings.navBarHorizontalPaddingDp} dp", settings.navBarHorizontalPaddingDp, 4..36) { set(NavBarHorizontalPaddingDpKey, it) }
                StudioIntSlider("Bottom margin", "${settings.navBarBottomMarginDp} dp", settings.navBarBottomMarginDp, 4..28) { set(NavBarBottomMarginDpKey, it) }
            }
        }

        // 3. Mini Player Controls
        Surface(
            shape = groupedItemShape(2, 3),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Mini player", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                StudioIntSlider("Bar height", "${settings.miniPlayerHeightDp} dp", settings.miniPlayerHeightDp, 54..82) { set(MiniPlayerHeightDpKey, it) }
                StudioIntSlider("Card corner radius", "${settings.miniPlayerCornerDp} dp", settings.miniPlayerCornerDp, 10..38) { set(MiniPlayerCornerDpKey, it) }
                StudioIntSlider("Artwork corner radius", "${settings.miniPlayerArtCornerDp} dp", settings.miniPlayerArtCornerDp, 4..32) { set(MiniPlayerArtCornerDpKey, it) }
                StudioIntSlider("Side margin", "${settings.miniPlayerHorizontalPaddingDp} dp", settings.miniPlayerHorizontalPaddingDp, 4..28) { set(MiniPlayerHorizontalPaddingDpKey, it) }
                StudioIntSlider("Gap above nav bar", "${settings.miniPlayerGapDp} dp", settings.miniPlayerGapDp, 2..20) { set(MiniPlayerGapDpKey, it) }
                StudioInlineSwitch("Show progress bar", settings.miniPlayerShowProgress) { set(MiniPlayerShowProgressKey, it) }
                if (settings.miniPlayerShowProgress) {
                    StudioInlineSwitch("Wavy progress style", settings.miniPlayerWavyProgress) { set(MiniPlayerWavyProgressKey, it) }
                }
                StudioInlineSwitch("Show Previous button", settings.miniPlayerShowPrevNext) { set(MiniPlayerShowPrevNextKey, it) }
                StudioInlineSwitch("Show live audio bars", settings.miniPlayerShowLiveBars) { set(MiniPlayerShowLiveBarsKey, it) }
            }
        }
    }
}

@Composable
private fun StudioIntSlider(
    label: String,
    valueText: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

@Composable
private fun StudioInlineSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
