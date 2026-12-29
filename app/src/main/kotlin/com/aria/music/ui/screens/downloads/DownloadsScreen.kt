package com.aria.music.ui.screens.downloads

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveSectionHeader
import com.aria.music.ui.components.M3EBadgeIconTile
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.components.groupedItemShape
import com.aria.music.ui.motion.m3eFloatIdle
import com.aria.music.ui.motion.m3ePressSquish

/**
 * Dedicated Offline Downloads Manager screen (ArchiveTune #25):
 * shows live download progress bars, searchable offline tracks, Play All, remove single, or clear all.
 */
@Composable
fun DownloadsScreen(
    offlineTracks: List<MediaMetadata>,
    activeDownloads: Map<String, Float>,
    audioCacheBytes: Long,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayTracks: (List<MediaMetadata>, Int) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onClearAllCache: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(offlineTracks, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) offlineTracks
        else offlineTracks.filter { it.title.lowercase().contains(q) || it.artistText.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding.calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "dl_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Offline Downloads", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${offlineTracks.size} cached · ${String.format("%.1f MB", audioCacheBytes / (1024.0 * 1024.0))}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (audioCacheBytes > 0L) {
                    IconButton(onClick = onClearAllCache) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear all offline cache", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item(key = "dl_search", contentType = "search") {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Text("Filter offline songs…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        if (activeDownloads.isNotEmpty()) {
            item(key = "dl_active_hdr", contentType = "subheader") { ExpressiveSectionHeader("Downloading (${activeDownloads.size})") }
            itemsIndexed(activeDownloads.entries.toList(), key = { _, e -> "act_${e.key}" }, contentType = { _, _ -> "active" }) { _, (id, frac) ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(id, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${(frac * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.primary)
                        }
                        LinearWavyProgressIndicator(
                            progress = { frac.coerceIn(0f, 1f) },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        if (filtered.isNotEmpty()) {
            item(key = "dl_play_all", contentType = "cta") {
                val playSrc = remember { MutableInteractionSource() }
                Button(
                    onClick = { onPlayTracks(filtered, 0) },
                    shape = CircleShape,
                    interactionSource = playSrc,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).m3ePressSquish(playSrc, pressedScale = 0.96f),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Play all offline (${filtered.size})")
                }
            }
            itemsIndexed(filtered, key = { _, m -> m.id }, contentType = { _, _ -> "track" }) { idx, track ->
                Surface(
                    shape = groupedItemShape(idx, filtered.size),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    onClick = { onPlayTracks(filtered, idx) },
                    modifier = Modifier.fillMaxWidth().animateItem(),
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ArtImage(track.thumbnailUrl, track.title, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(48.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artistText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.OfflinePin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        IconButton(onClick = { onRemoveTrack(track.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove offline copy", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            item(key = "dl_empty", contentType = "empty") {
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        M3EBadgeIconTile(
                            Icons.Rounded.OfflinePin,
                            M3EShapes.cookie4,
                            size = 60.dp,
                            iconSize = 28.dp,
                            modifier = Modifier.m3eFloatIdle(amplitudeDp = 4f),
                        )
                        Text("No offline tracks cached yet", style = MaterialTheme.typography.titleMedium)
                        Text("Tap Save for offline on any song or playlist to listen without data.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
