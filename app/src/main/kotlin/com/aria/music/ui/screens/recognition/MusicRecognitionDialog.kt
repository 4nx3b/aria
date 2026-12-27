package com.aria.music.ui.screens.recognition

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.aria.music.recognition.MusicRecognizer
import com.aria.music.recognition.RecognitionConfig
import com.aria.music.recognition.RecognizedTrack
import kotlinx.coroutines.launch

/**
 * Music Recognition dialog with exact 3-state `RECORD_AUDIO` runtime permission flow
 * per `android-permissions-security` skill (ArchiveTune #39).
 */
@Composable
fun MusicRecognitionDialog(
    config: RecognitionConfig,
    onMatchFound: (RecognizedTrack) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var listening by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf(
            if (config.endpointUrl.isBlank()) "No recognition endpoint configured yet. Set one in Settings → Multi-Source & Recognition."
            else "Tap Listen to identify music playing around you (5s capture).",
        )
    }
    var permanentlyDenied by remember { mutableStateOf(false) }

    fun startCapture() {
        listening = true
        status = "Listening (5s)…"
        scope.launch {
            MusicRecognizer.recordAndIdentify(config)
                .onSuccess { match ->
                    listening = false
                    status = "Found: ${match.title} — ${match.artist}"
                    onMatchFound(match)
                }
                .onFailure { err ->
                    listening = false
                    status = err.message ?: "Recognition failed"
                }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            permanentlyDenied = false
            startCapture()
        } else {
            val activity = context as? ComponentActivity
            permanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
            status = if (permanentlyDenied) "Microphone permission denied. Open App Settings to enable."
            else "Microphone permission is needed to listen for songs."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Identify Music", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (listening) {
                    CircularProgressIndicator(modifier = Modifier.size(44.dp))
                } else {
                    Icon(
                        if (config.endpointUrl.isBlank()) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Button(
                enabled = !listening && config.endpointUrl.isNotBlank(),
                shape = CircleShape,
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    when {
                        granted -> startCapture()
                        permanentlyDenied -> context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            },
                        )
                        else -> permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
            ) { Text(if (permanentlyDenied) "App Settings" else "Listen") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
