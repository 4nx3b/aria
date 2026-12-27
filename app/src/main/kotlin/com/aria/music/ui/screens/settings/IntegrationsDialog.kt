package com.aria.music.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aria.music.integrations.LastFmClient
import com.aria.music.integrations.LastFmConfig
import com.aria.music.integrations.LastFmTrackRow
import com.aria.music.models.AriaSettings
import kotlinx.coroutines.launch

/**
 * Combined Social, Scrobbling & Cloud Backup Sync configuration dialog (ArchiveTune #34–#37):
 * - Last.fm API key/secret + mobile session login + live recent/top tracks dashboard
 * - ListenBrainz user token
 * - Discord Gateway RPC token (with honest ToS note)
 * - WebDAV / Nextcloud URL + credentials & SAF Cloud Folder sync trigger
 */
@Composable
fun IntegrationsDialog(
    settings: AriaSettings,
    onSave: (
        lfmKey: String,
        lfmSecret: String,
        lfmUser: String,
        lfmSession: String,
        lbToken: String,
        discordToken: String,
        webDavUrl: String,
        webDavUser: String,
        webDavPass: String,
    ) -> Unit,
    onPickSafFolder: () -> Unit,
    onUploadWebDavNow: (url: String, user: String, pass: String) -> Unit,
    onRestoreWebDavNow: (url: String, user: String, pass: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var lfmKey by remember { mutableStateOf(settings.lastFmApiKey) }
    var lfmSecret by remember { mutableStateOf(settings.lastFmApiSecret) }
    var lfmUser by remember { mutableStateOf(settings.lastFmUsername) }
    var lfmPass by remember { mutableStateOf("") }
    var lfmSession by remember { mutableStateOf(settings.lastFmSessionKey) }
    var lbToken by remember { mutableStateOf(settings.listenBrainzToken) }
    var discordToken by remember { mutableStateOf(settings.discordToken) }
    var webDavUrl by remember { mutableStateOf(settings.webDavUrl) }
    var webDavUser by remember { mutableStateOf(settings.webDavUser) }
    var webDavPass by remember { mutableStateOf(settings.webDavPassword) }

    var statusMsg by remember { mutableStateOf<String?>(null) }
    var lfmRows by remember { mutableStateOf<List<LastFmTrackRow>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scrobbling, Discord & Cloud Sync", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(400.dp)) {
                item { Text("Last.fm Scrobbler & Stats", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                item { OutlinedTextField(lfmKey, { lfmKey = it }, label = { Text("Last.fm API Key") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(lfmSecret, { lfmSecret = it }, label = { Text("Last.fm API Secret") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(lfmUser, { lfmUser = it }, label = { Text("Last.fm Username") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(lfmPass, { lfmPass = it }, label = { Text("Password (only to fetch session)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    LastFmClient.getMobileSession(lfmKey, lfmSecret, lfmUser, lfmPass)
                                        .onSuccess { sk -> lfmSession = sk; lfmPass = ""; statusMsg = "Last.fm session acquired!" }
                                        .onFailure { statusMsg = "Last.fm auth failed: ${it.message}" }
                                }
                            },
                            enabled = lfmKey.isNotBlank() && lfmSecret.isNotBlank() && lfmUser.isNotBlank() && lfmPass.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) { Text("Auth") }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    LastFmClient.getTopTracks(LastFmConfig(lfmKey, lfmSecret, lfmSession, lfmUser))
                                        .onSuccess { lfmRows = it; statusMsg = "Loaded ${it.size} top tracks" }
                                        .onFailure { statusMsg = "Stats error: ${it.message}" }
                                }
                            },
                            enabled = lfmKey.isNotBlank() && lfmUser.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) { Text("Top Tracks") }
                    }
                }
                if (lfmSession.isNotBlank()) {
                    item { Text("Session active ✓", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                }
                items(lfmRows.take(5)) { row ->
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(row.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("${row.artist} · ${row.subtitle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                item { Text("ListenBrainz", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
                item { OutlinedTextField(lbToken, { lbToken = it }, label = { Text("ListenBrainz user token") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()) }

                item { Text("Discord Rich Presence", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
                item {
                    OutlinedTextField(discordToken, { discordToken = it }, label = { Text("Discord token (optional)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                    Text("Uses wss://gateway.discord.gg; user tokens are optional and at your own risk.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                item { Text("Cloud Backup Sync (SAF Folder & WebDAV)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
                item {
                    OutlinedButton(onClick = onPickSafFolder, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                        Text("Sync to Drive / Nextcloud / Local Folder")
                    }
                }
                item { OutlinedTextField(webDavUrl, { webDavUrl = it }, label = { Text("WebDAV file URL (https://.../aria-backup.json)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(webDavUser, { webDavUser = it }, label = { Text("WebDAV username") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(webDavPass, { webDavPass = it }, label = { Text("WebDAV password / app token") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onUploadWebDavNow(webDavUrl, webDavUser, webDavPass) },
                            enabled = webDavUrl.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) { Text("Upload") }
                        OutlinedButton(
                            onClick = { onRestoreWebDavNow(webDavUrl, webDavUser, webDavPass) },
                            enabled = webDavUrl.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) { Text("Restore") }
                    }
                }
                statusMsg?.let { msg ->
                    item { Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        lfmKey.trim(),
                        lfmSecret.trim(),
                        lfmUser.trim(),
                        lfmSession.trim(),
                        lbToken.trim(),
                        discordToken.trim(),
                        webDavUrl.trim(),
                        webDavUser.trim(),
                        webDavPass,
                    )
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
