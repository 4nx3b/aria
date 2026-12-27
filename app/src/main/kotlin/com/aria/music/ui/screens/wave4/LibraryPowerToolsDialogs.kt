package com.aria.music.ui.screens.wave4

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.mixit.MixItSeed
import com.aria.music.mixit.MixItVibe
import com.aria.music.models.CuratedSeedPalette
import com.aria.music.models.MediaMetadata
import com.aria.music.profiles.UserProfileSpace
import com.aria.music.songedit.SongMetadataOverride
import com.aria.music.storage.CachedItemInfo

/** #18 Non-destructive song metadata, cover URL, and custom lyrics override dialog. */
@Composable
fun SongEditDialog(
    track: MediaMetadata,
    existing: SongMetadataOverride?,
    onSave: (SongMetadataOverride) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title ?: track.title) }
    var artist by remember { mutableStateOf(existing?.artist ?: track.artistText) }
    var album by remember { mutableStateOf(existing?.album ?: track.album?.title.orEmpty()) }
    var coverUrl by remember { mutableStateOf(existing?.coverUrl ?: track.thumbnailUrl.orEmpty()) }
    var customLyrics by remember { mutableStateOf(existing?.customLyrics.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit song metadata") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(340.dp)) {
                item { OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(artist, { artist = it }, label = { Text("Artist") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(album, { album = it }, label = { Text("Album") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(coverUrl, { coverUrl = it }, label = { Text("Custom artwork URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item {
                    OutlinedTextField(
                        customLyrics,
                        { customLyrics = it },
                        label = { Text("Custom lyrics / LRC (optional)") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        SongMetadataOverride(
                            songId = track.id,
                            title = title.trim().takeIf { it.isNotBlank() && it != track.title },
                            artist = artist.trim().takeIf { it.isNotBlank() && it != track.artistText },
                            album = album.trim().takeIf { it.isNotBlank() },
                            coverUrl = coverUrl.trim().takeIf { it.isNotBlank() && it != track.thumbnailUrl },
                            customLyrics = customLyrics.takeIf { it.isNotBlank() },
                        ),
                    )
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    TextButton(onClick = { onClear(); onDismiss() }) { Text("Reset") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** #19 Custom playlist cover generator (2x2 track mosaic or editorial gradient monogram). */
@Composable
fun PlaylistCoverDialog(
    playlistName: String,
    hasArtwork: Boolean,
    onGenerateMosaic: () -> Unit,
    onGenerateGradient: (topColor: Int, bottomColor: Int, monogram: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var monogram by remember { mutableStateOf(playlistName.take(2).uppercase()) }
    var selectedIdx by remember { mutableIntStateOf(0) }
    val palettes = listOf(
        0xFFFF5C8A.toInt() to 0xFF3E1838.toInt(),
        0xFF7C4DFF.toInt() to 0xFF1A1446.toInt(),
        0xFF0091EA.toInt() to 0xFF0D2842.toInt(),
        0xFF00BFA5.toInt() to 0xFF0B3530.toInt(),
        0xFFFF9100.toInt() to 0xFF3C2008.toInt(),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate playlist cover") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = monogram,
                    onValueChange = { monogram = it.take(3).uppercase() },
                    label = { Text("Monogram (1-3 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palettes.forEachIndexed { idx, (top, _) ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(top))
                                .clickable { selectedIdx = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selectedIdx == idx) {
                                Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White))
                            }
                        }
                    }
                }
                if (hasArtwork) {
                    OutlinedButton(onClick = { onGenerateMosaic(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Build 2×2 track mosaic")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val (t, b) = palettes[selectedIdx]
                    onGenerateGradient(t, b, monogram)
                    onDismiss()
                },
            ) { Text("Create gradient") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** #20 MixIt Smart DJ Queue builder dialog. */
@Composable
fun MixItDialog(
    initialAiFilter: Boolean,
    onBuildAndPlay: (MixItSeed, MixItVibe, Int, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var seed by remember { mutableStateOf(MixItSeed.ALL) }
    var vibe by remember { mutableStateOf(MixItVibe.BALANCED) }
    var count by remember { mutableIntStateOf(25) }
    var aiFilter by remember { mutableStateOf(initialAiFilter) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MixIt Smart Queue") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Source pool", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MixItSeed.entries, key = { it.name }) { s ->
                        Surface(
                            shape = if (seed == s) RoundedCornerShape(10.dp) else CircleShape,
                            color = if (seed == s) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { seed = s },
                        ) {
                            Text(s.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                Text("Mix vibe", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MixItVibe.entries, key = { it.name }) { v ->
                        Surface(
                            shape = if (vibe == v) RoundedCornerShape(10.dp) else CircleShape,
                            color = if (vibe == v) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { vibe = v },
                        ) {
                            Text(v.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                Text("Queue length: $count tracks", style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
                Slider(value = count.toFloat(), onValueChange = { count = it.toInt() }, valueRange = 10f..60f)
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Filter AI / sped-up tracks", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = aiFilter, onCheckedChange = { aiFilter = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onBuildAndPlay(seed, vibe, count, aiFilter); onDismiss() }) {
                Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Play mix")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** #21 Local Multi-Profile User Spaces switcher dialog (with optional PIN lock). */
@Composable
fun ProfileSpacesDialog(
    profiles: List<UserProfileSpace>,
    activeId: String,
    onSwitch: (UserProfileSpace, enteredPin: String) -> Boolean,
    onCreate: (name: String, seedArgb: Int, pin: String?) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var selectedSeed by remember { mutableIntStateOf(CuratedSeedPalette.all.first().colorArgb) }
    var pinPromptProfile by remember { mutableStateOf<UserProfileSpace?>(null) }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profile Spaces") },
        text = {
            if (creating) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(newName, { newName = it }, label = { Text("Space name (e.g. Focus, Workout)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        newPin,
                        { if (it.length <= 6) newPin = it.filter(Char::isDigit) },
                        label = { Text("Optional PIN (digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CuratedSeedPalette.all, key = { it.name }) { pal ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(pal.colorArgb))
                                    .clickable { selectedSeed = pal.colorArgb },
                            )
                        }
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(260.dp)) {
                    items(profiles, key = { it.id }) { prof ->
                        val active = prof.id == activeId
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = {
                                if (prof.pinSha256 != null && !active) {
                                    enteredPin = ""
                                    pinError = false
                                    pinPromptProfile = prof
                                } else {
                                    onSwitch(prof, "")
                                    onDismiss()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(32.dp).clip(CircleShape).background(Color(prof.seedColorArgb)), contentAlignment = Alignment.Center) {
                                    Icon(if (prof.pinSha256 != null) Icons.Rounded.Lock else Icons.Rounded.Person, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prof.name, fontWeight = FontWeight.SemiBold)
                                    Text(if (active) "Active space" else if (prof.pinSha256 != null) "PIN protected" else "Tap to switch", style = MaterialTheme.typography.labelSmall)
                                }
                                if (prof.id != "main") {
                                    IconButton(onClick = { onDelete(prof.id) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete space", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (creating) {
                Button(onClick = { onCreate(newName, selectedSeed, newPin.takeIf { it.isNotBlank() }); creating = false; newName = ""; newPin = "" }) {
                    Text("Create")
                }
            } else {
                Button(onClick = { creating = true }) { Text("New space") }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (creating) creating = false else onDismiss() }) { Text(if (creating) "Back" else "Close") }
        },
    )

    pinPromptProfile?.let { prof ->
        AlertDialog(
            onDismissRequest = { pinPromptProfile = null },
            title = { Text("Enter PIN for ${prof.name}") },
            text = {
                OutlinedTextField(
                    enteredPin,
                    { enteredPin = it.filter(Char::isDigit).take(6); pinError = false },
                    label = { Text("PIN") },
                    isError = pinError,
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onSwitch(prof, enteredPin)) {
                            pinPromptProfile = null
                            onDismiss()
                        } else {
                            pinError = true
                        }
                    },
                ) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { pinPromptProfile = null }) { Text("Cancel") } },
        )
    }
}

/** #22 Granular Storage Manager & Export Cached Streams sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageCacheManagerSheet(
    items: List<CachedItemInfo>,
    titleLookup: (String) -> String,
    onExport: (CachedItemInfo, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Cached Tracks (${items.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Export saves offline audio to Downloads/AriaMusic/.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (items.isEmpty()) {
                Text("No cached audio files found.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 20.dp))
            } else {
                LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(items, key = { it.mediaId }) { item ->
                        val title = titleLookup(item.mediaId)
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(String.format("%.2f MB", item.cachedBytes / (1024.0 * 1024.0)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onExport(item, title) }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Rounded.Download, "Export to Downloads", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { onDelete(item.mediaId) }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, "Remove cached file", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
