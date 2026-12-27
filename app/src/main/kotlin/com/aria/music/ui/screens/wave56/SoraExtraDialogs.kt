package com.aria.music.ui.screens.wave56

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aria.music.cast.DiscoveredRenderer
import com.aria.music.cast.SsdpDiscovery
import com.aria.music.core.updater.AriaUpdater
import com.aria.music.core.updater.ReleaseUpdateInfo
import com.aria.music.link.LanRemoteServer
import com.aria.music.models.AriaSettings
import com.aria.music.modules.SafePresetPack
import kotlinx.coroutines.launch

/** #29 PIN-protected local Wi-Fi HTTP Remote Server control dialog. */
@Composable
fun LanRemoteDialog(
    snapshotProvider: () -> LanRemoteServer.RemoteSnapshot,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onDismiss: () -> Unit,
) {
    var running by remember { mutableStateOf(LanRemoteServer.isRunning()) }
    var pin by remember { mutableStateOf(LanRemoteServer.activePin.ifBlank { "1234" }) }
    var url by remember {
        mutableStateOf(
            if (running) "http://${LanRemoteServer.localIpAddress()}:${LanRemoteServer.runningPort}/?pin=${LanRemoteServer.activePin}" else "",
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("LAN Remote Control") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Control Aria from any phone or browser on the same Wi-Fi network. Stops automatically when toggled off.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                    label = { Text("Pairing PIN (digits)") },
                    singleLine = true,
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (running && url.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Server running on Wi-Fi:", style = MaterialTheme.typography.labelSmall)
                            Text(url, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (running) {
                        LanRemoteServer.stop()
                        running = false
                        url = ""
                    } else {
                        url = LanRemoteServer.start(
                            port = 8765,
                            pin = pin.ifBlank { "1234" },
                            snapshotProvider = snapshotProvider,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onPrev = onPrev,
                        )
                        running = true
                    }
                },
            ) { Text(if (running) "Stop server" else "Start server") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** #30 FOSS SSDP / DLNA Local MediaRenderer scanner dialog. */
@Composable
fun DlnaScannerDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<DiscoveredRenderer>>(emptyList()) }
    var note by remember { mutableStateOf("Tap Scan to discover DLNA / UPnP audio renderers on Wi-Fi.") }

    fun scan() {
        scanning = true
        note = "Scanning local Wi-Fi (SSDP multicast)…"
        scope.launch {
            val found = SsdpDiscovery.discoverRenderers()
            devices = found
            scanning = false
            note = if (found.isEmpty()) "No DLNA/UPnP renderers answered within 3s." else "Found ${found.size} receiver(s)."
        }
    }

    LaunchedEffect(Unit) { scan() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("DLNA / Local Receivers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(devices, key = { it.location.ifBlank { it.host } }) { d ->
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(d.host, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(d.server, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { scan() }, enabled = !scanning) { Text(if (scanning) "Scanning…" else "Scan again") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** #27 In-app GitHub Releases updater & changelog viewer. */
@Composable
fun UpdaterDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var info by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        AriaUpdater.checkLatestRelease()
            .onSuccess { info = it }
            .onFailure { error = it.message ?: "Check failed" }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Updates & Changelog") },
        text = {
            when {
                loading -> Text("Checking GitHub Releases…")
                error != null -> Text("Error: $error", color = MaterialTheme.colorScheme.error)
                info != null -> {
                    val i = info!!
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (i.updateAvailable) "Update available: ${i.latestTag}" else "You're up to date (${i.currentVersion})",
                            fontWeight = FontWeight.Bold,
                            color = if (i.updateAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text("Installed: ${i.currentVersion}  ·  Latest: ${i.latestTag}", style = MaterialTheme.typography.labelSmall)
                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                            Text(i.releaseNotes.take(900), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            info?.let { i ->
                Button(
                    onClick = {
                        val target = i.apkDownloadUrl ?: i.releaseUrl
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                    },
                ) { Text(if (i.updateAvailable) "Download APK" else "Open release") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** #34 Safe local JSON Theme + Player Studio + DSP Preset Pack exporter/importer. */
@Composable
fun PresetPackDialog(
    settings: AriaSettings,
    onExportJson: (fileName: String, body: String) -> Unit,
    onImportPack: (SafePresetPack) -> Unit,
    onDismiss: () -> Unit,
) {
    var raw by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Theme & DSP Preset Packs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Export or import safe JSON packs (font, theme, player style, seek bar, EQ & Rust FX — no executable code).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = {
                        onExportJson("aria-preset-pack.json", SafePresetPack.fromSettings(settings))
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Export current setup as JSON") }
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it; err = null },
                    label = { Text("Paste preset pack JSON to apply") },
                    minLines = 4,
                    isError = err != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    SafePresetPack.decode(raw)
                        .onSuccess { pack -> onImportPack(pack); onDismiss() }
                        .onFailure { e -> err = e.message ?: "Invalid pack JSON" }
                },
            ) { Text("Apply pack") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
