package com.aria.music.ui.screens.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.extensions.formatDurationSeconds
import com.aria.music.models.LyricsData
import com.aria.music.models.LyricsSearchCandidate
import java.util.Locale

/**
 * Adjusts synced lyrics timing offset (-5.0s to +5.0s) in 100ms increments
 * (inspired by ArchiveTune's LyricsSyncOffsetDialog).
 */
@Composable
fun LyricsSyncOffsetDialog(
    currentOffsetMs: Long,
    onApply: (Long) -> Unit,
    onDismiss: () -> Unit,
    currentPositionMs: Long = 0L,
    firstLyricLineMs: Long? = null,
    firstLyricLineText: String? = null,
) {
    var offsetMs by remember { mutableLongStateOf(currentOffsetMs.coerceIn(-5000L, 5000L)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lyrics sync offset") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(Locale.US, "%+.1fs", offsetMs / 1000.0),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    "Positive values show lyrics earlier; negative values delay them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (firstLyricLineMs != null && !firstLyricLineText.isNullOrBlank()) {
                    FilledTonalButton(
                        onClick = {
                            val delta = (firstLyricLineMs - currentPositionMs).coerceIn(-5000L, 5000L)
                            offsetMs = ((delta / 100L) * 100L)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            "Tap-sync to \"${firstLyricLineText.take(24)}\"",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Slider(
                    value = offsetMs.toFloat(),
                    onValueChange = { offsetMs = ((it / 100f).toInt() * 100L).coerceIn(-5000L, 5000L) },
                    valueRange = -5000f..5000f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(-500L to "-0.5s", -100L to "-0.1s", 0L to "Reset", 100L to "+0.1s", 500L to "+0.5s").forEach { (delta, label) ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = {
                                offsetMs = if (delta == 0L) 0L else (offsetMs + delta).coerceIn(-5000L, 5000L)
                            },
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(offsetMs); onDismiss() }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Interactive manual search against LRCLib so users can override mismatched lyrics
 * (inspired by ArchiveTune & Mornye).
 */
@Composable
fun ManualLyricsSearchDialog(
    initialQuery: String,
    results: List<LyricsSearchCandidate>,
    searching: Boolean,
    onSearch: (String) -> Unit,
    onSelect: (LyricsData) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search lyrics manually") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text("Song & artist") },
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalButton(onClick = { onSearch(query) }, shape = CircleShape) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", modifier = Modifier.size(18.dp))
                    }
                }
                when {
                    searching -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                    results.isEmpty() -> Text(
                        "Enter a title or artist and tap Search to query LRCLib.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                    else -> LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(results, key = { it.id }) { candidate ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelect(candidate.lyricsData)
                                        onDismiss()
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(candidate.trackName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            listOfNotNull(candidate.artistName, candidate.durationSec.takeIf { it > 0 }?.formatDurationSeconds()).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = if (candidate.synced) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    ) {
                                        Text(
                                            if (candidate.synced) "Synced" else "Plain",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (candidate.synced) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
