package com.aria.music.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aria.music.models.AriaSettings
import com.aria.music.sources.AudioSourceId
import com.aria.music.sources.AudioSourceRouter
import com.aria.music.sources.HealthStatus
import com.aria.music.sources.InstanceHealthResult
import kotlinx.coroutines.launch

/**
 * Unified Multi-Source Priority, Token & Instance Health Tester dialog (ArchiveTune #39–#46).
 */
@Composable
fun SourcesDialog(
    settings: AriaSettings,
    onSave: (
        sourceOrderCsv: String,
        scClientId: String,
        qobuzUrl: String,
        tidalUrl: String,
        spotifyToken: String,
        telegramBotToken: String,
        recogEndpoint: String,
        recogToken: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val ordered = remember {
        mutableStateListOf<AudioSourceId>().apply { addAll(settings.audioSourceOrder) }
    }
    var scClientId by remember { mutableStateOf(settings.soundCloudClientId) }
    var qobuzUrl by remember { mutableStateOf(settings.qobuzInstanceUrl) }
    var tidalUrl by remember { mutableStateOf(settings.tidalInstanceUrl) }
    var spotifyToken by remember { mutableStateOf(settings.spotifyBearerToken) }
    var telegramBotToken by remember { mutableStateOf(settings.telegramBotToken) }
    var recogEndpoint by remember { mutableStateOf(settings.recognitionEndpointUrl) }
    var recogToken by remember { mutableStateOf(settings.recognitionApiToken) }
    var healthNote by remember { mutableStateOf<String?>(null) }

    fun formatHealth(label: String, r: InstanceHealthResult): String = when (r.status) {
        HealthStatus.ONLINE -> "$label: ONLINE (${r.latencyMs}ms)"
        HealthStatus.DEPRECATED -> "$label: DEPRECATED (${r.note})"
        HealthStatus.FAILED -> "$label: FAILED (${r.note})"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audio Sources & Recognition", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(410.dp)) {
                item { Text("Source priority order", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                itemsIndexed(ordered, key = { _, s -> s.name }) { idx, src ->
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${src.label}", style = MaterialTheme.typography.labelLarge)
                                if (src.requiresToken) {
                                    Text("Requires user token/endpoint", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(
                                onClick = { if (idx > 0) { val t = ordered.removeAt(idx); ordered.add(idx - 1, t) } },
                                enabled = idx > 0,
                                modifier = Modifier.size(32.dp),
                            ) { Icon(Icons.Rounded.ArrowUpward, "Move up", modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = { if (idx < ordered.lastIndex) { val t = ordered.removeAt(idx); ordered.add(idx + 1, t) } },
                                enabled = idx < ordered.lastIndex,
                                modifier = Modifier.size(32.dp),
                            ) { Icon(Icons.Rounded.ArrowDownward, "Move down", modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
                item { Text("Connectors & Instance Health", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
                item { OutlinedTextField(scClientId, { scClientId = it }, label = { Text("SoundCloud client_id") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(qobuzUrl, { qobuzUrl = it }, label = { Text("Qobuz API instance URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(tidalUrl, { tidalUrl = it }, label = { Text("Tidal API instance URL") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { scope.launch { healthNote = formatHealth("Qobuz", AudioSourceRouter.testInstanceHealth(qobuzUrl)) } },
                            enabled = qobuzUrl.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) { Text("Test Qobuz") }
                        OutlinedButton(
                            onClick = { scope.launch { healthNote = formatHealth("Tidal", AudioSourceRouter.testInstanceHealth(tidalUrl)) } },
                            enabled = tidalUrl.isNotBlank(),
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) { Text("Test Tidal") }
                    }
                }
                healthNote?.let { item { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) } }
                item { OutlinedTextField(spotifyToken, { spotifyToken = it }, label = { Text("Spotify Web API bearer token") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()) }
                item {
                    OutlinedTextField(telegramBotToken, { telegramBotToken = it }, label = { Text("Telegram Bot token (TDLib .so external)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                }
                item { Text("Music Recognition (Mic)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
                item { OutlinedTextField(recogEndpoint, { recogEndpoint = it }, label = { Text("Recognition API URL (e.g. https://api.audd.io/)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(recogToken, { recogToken = it }, label = { Text("Recognition API token") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        ordered.joinToString(",") { it.name },
                        scClientId.trim(),
                        qobuzUrl.trim(),
                        tidalUrl.trim(),
                        spotifyToken.trim(),
                        telegramBotToken.trim(),
                        recogEndpoint.trim(),
                        recogToken.trim(),
                    )
                    onDismiss()
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
