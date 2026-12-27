package com.aria.music.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aria.music.constants.PlayerBackdropStyle
import com.aria.music.constants.PlayerStyle
import com.aria.music.constants.SeekBarStyle
import com.aria.music.models.AriaSettings
import com.aria.music.ui.components.ExpressiveWavySeekBar

/**
 * Player Layout Studio inspired by Sora (`ui/player/studio`):
 * Live interactive customization for Now Playing seek bar style, artwork frame,
 * corner radius, backdrop engine, Canvas motion, and bottom output pill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerStudioSheet(
    settings: AriaSettings,
    onSelectPlayerStyle: (PlayerStyle) -> Unit,
    onSelectBackdrop: (PlayerBackdropStyle) -> Unit,
    onSelectSeekBarStyle: (SeekBarStyle) -> Unit,
    onArtworkRadiusChange: (Int) -> Unit,
    onArtworkScaleChange: (Int) -> Unit = {},
    onToggleCanvasMotion: (Boolean) -> Unit,
    onToggleBottomRoutePill: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Player Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Customize Now Playing layout, progress bar geometry, and artwork framing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Live seek bar preview
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Progress bar style", style = MaterialTheme.typography.titleSmall)
                    ExpressiveWavySeekBar(
                        progress = 0.56f,
                        playing = true,
                        activeColor = MaterialTheme.colorScheme.primary,
                        inactiveColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                        seekBarStyle = settings.seekBarStyle,
                        onSeekPreview = {},
                        onSeekCommit = {},
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SeekBarStyle.entries, key = { it.name }) { s ->
                            val selected = settings.seekBarStyle == s
                            Surface(
                                shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                onClick = { onSelectSeekBarStyle(s) },
                            ) {
                                Text(s.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
            }

            // Artwork style
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Artwork frame", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PlayerStyle.entries, key = { it.name }) { style ->
                        val selected = settings.playerStyle == style
                        Surface(
                            shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { onSelectPlayerStyle(style) },
                        ) {
                            Text(style.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                    }
                }
            }

            // Backdrop style
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backdrop engine", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PlayerBackdropStyle.entries, key = { it.name }) { style ->
                        val selected = settings.playerBackdropStyle == style
                        Surface(
                            shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { onSelectBackdrop(style) },
                        ) {
                            Text(style.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                        }
                    }
                }
            }

            // Artwork size slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Artwork thumbnail size: ${settings.artworkScalePct}%",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    )
                    if (settings.artworkScalePct != 100) {
                        androidx.compose.material3.TextButton(onClick = { onArtworkScaleChange(100) }) {
                            Text("Reset")
                        }
                    }
                }
                Slider(
                    value = settings.artworkScalePct.toFloat(),
                    onValueChange = { onArtworkScaleChange(it.toInt()) },
                    valueRange = 65f..110f,
                )
            }

            // Corner radius slider
            Column {
                Text(
                    "Artwork corner radius: ${settings.artworkRadiusDp}dp",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                )
                Slider(
                    value = settings.artworkRadiusDp.toFloat(),
                    onValueChange = { onArtworkRadiusChange(it.toInt()) },
                    valueRange = 8f..40f,
                )
            }

            // Studio toggles
            StudioSwitchRow("Canvas motion artwork", "Subtle GPU Ken Burns zoom while playing", settings.canvasMotionEnabled, onToggleCanvasMotion)
            StudioSwitchRow("Show output route pill", "Display Speaker / BT / USB chip at bottom", settings.showBottomRoutePill, onToggleBottomRoutePill)
        }
    }
}

@Composable
private fun StudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
