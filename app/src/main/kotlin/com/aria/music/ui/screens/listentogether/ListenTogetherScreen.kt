package com.aria.music.ui.screens.listentogether

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aria.music.listentogether.ListenTogetherManager

/**
 * Listen Together WebSocket room & chat screen compatible with
 * `4nx3b/ArchiveTune/listentogether-server` (ArchiveTune #38).
 */
@Composable
fun ListenTogetherScreen(
    manager: ListenTogetherManager,
    defaultServerUrl: String,
    defaultDisplayName: String,
    currentTrackId: String?,
    currentPositionMs: Long,
    isPlaying: Boolean,
    bottomPadding: PaddingValues,
    onSaveConfig: (serverUrl: String, displayName: String) -> Unit,
    onBack: () -> Unit,
) {
    val state by manager.state.collectAsState()
    var serverUrl by remember(defaultServerUrl) { mutableStateOf(defaultServerUrl) }
    var roomCode by remember { mutableStateOf(state.roomCode.ifBlank { "ARIA01" }) }
    var displayName by remember(defaultDisplayName) { mutableStateOf(defaultDisplayName.ifBlank { "Listener" }) }
    var chatDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomPadding.calculateBottomPadding() + 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Column(modifier = Modifier.weight(1f)) {
                Text("Listen Together", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(state.statusText, style = MaterialTheme.typography.labelSmall, color = if (state.connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.connected && currentTrackId != null) {
                IconButton(onClick = { manager.sendSync(currentTrackId, currentPositionMs, isPlaying) }) {
                    Icon(Icons.Rounded.Sync, "Broadcast playback position", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("WebSocket server (ws:// or wss://)") },
                    placeholder = { Text("wss://your-listentogether-server/ws") },
                    singleLine = true,
                    enabled = !state.connected,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = roomCode,
                        onValueChange = { roomCode = it.uppercase().take(12) },
                        label = { Text("Room code") },
                        singleLine = true,
                        enabled = !state.connected,
                        modifier = Modifier.weight(0.45f),
                    )
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Your name") },
                        singleLine = true,
                        enabled = !state.connected,
                        modifier = Modifier.weight(0.55f),
                    )
                }
                if (state.connected) {
                    OutlinedButton(
                        onClick = { manager.disconnect() },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.LinkOff, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Leave room ${state.roomCode}")
                    }
                } else {
                    Button(
                        onClick = {
                            onSaveConfig(serverUrl.trim(), displayName.trim())
                            manager.connect(serverUrl, roomCode, displayName)
                        },
                        shape = CircleShape,
                        enabled = serverUrl.isNotBlank() && roomCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Group, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Join / Create Room")
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (state.messages.isEmpty()) {
                item(key = "lt_empty") {
                    Text(
                        "Connect to a self-hosted ArchiveTune ListenTogether WebSocket server to sync playback and chat in real time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                items(state.messages, key = { it.id }) { msg ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (msg.pinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(msg.sender, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (msg.pinned) Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        if (state.connected) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = chatDraft,
                    onValueChange = { chatDraft = it },
                    placeholder = { Text("Send message…") },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = {
                        if (chatDraft.isNotBlank()) {
                            manager.sendChat(displayName, chatDraft)
                            chatDraft = ""
                        }
                    },
                    modifier = Modifier.height(48.dp).width(48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(12.dp))
                }
            }
        }
    }
}
