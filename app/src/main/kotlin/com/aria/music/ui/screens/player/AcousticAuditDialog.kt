package com.aria.music.ui.screens.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.aria.music.models.MediaMetadata
import com.aria.music.playback.AcousticAuditResult
import com.aria.music.playback.AcousticVerdict
import java.util.Locale

/**
 * Spek-style Acoustic Quality Audit modal dialog displaying a live-revealed
 * spectrogram rendered from Aria's 1024-pt Rust FFT engine, cutoff line, and verdict.
 */
@Composable
fun AcousticAuditDialog(
    track: MediaMetadata,
    onRunAudit: suspend (onProgress: (Float) -> Unit) -> Result<AcousticAuditResult>,
    onDismiss: () -> Unit,
) {
    var attempt by remember { mutableStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var result by remember { mutableStateOf<AcousticAuditResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val revealFraction = remember { Animatable(0f) }

    LaunchedEffect(track.id, attempt) {
        progress = 0f
        result = null
        errorMsg = null
        revealFraction.snapTo(0f)
        onRunAudit { p -> progress = p }
            .onSuccess { res ->
                result = res
                revealFraction.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            }
            .onFailure { err ->
                errorMsg = err.message ?: "Failed to decode audio stream"
            }
    }

    // Recycle bitmap promptly when dialog closes to keep RAM low
    DisposableEffect(result) {
        val bmp = result?.spectrogramBitmap
        onDispose {
            if (bmp != null && !bmp.isRecycled) {
                bmp.recycle()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Acoustic Quality Audit", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(track.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    errorMsg != null -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                    Text("Audit unavailable", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                                Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                        Button(onClick = { attempt++ }, shape = CircleShape) {
                            Text("Retry analysis")
                        }
                    }

                    result == null -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(34.dp))
                            Text(
                                "Decoding & running 1024-pt FFT… ${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().clip(CircleShape),
                            )
                        }
                    }

                    else -> {
                        val res = result!!
                        val imageBitmap = remember(res) { res.spectrogramBitmap.asImageBitmap() }
                        val nyquistHz = res.sampleRateHz / 2
                        val cutoffFrac = (res.estimatedCutoffHz.toFloat() / nyquistHz.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        val verdictBg = when (res.verdict) {
                            AcousticVerdict.TRUE_LOSSLESS, AcousticVerdict.HIGH_QUALITY -> MaterialTheme.colorScheme.primaryContainer
                            AcousticVerdict.SUSPECTED_UPSCALED -> MaterialTheme.colorScheme.tertiaryContainer
                            AcousticVerdict.TRANSCODED_LOW -> MaterialTheme.colorScheme.errorContainer
                        }
                        val verdictFg = when (res.verdict) {
                            AcousticVerdict.TRUE_LOSSLESS, AcousticVerdict.HIGH_QUALITY -> MaterialTheme.colorScheme.onPrimaryContainer
                            AcousticVerdict.SUSPECTED_UPSCALED -> MaterialTheme.colorScheme.onTertiaryContainer
                            AcousticVerdict.TRANSCODED_LOW -> MaterialTheme.colorScheme.onErrorContainer
                        }
                        val verdictIcon = when (res.verdict) {
                            AcousticVerdict.TRUE_LOSSLESS, AcousticVerdict.HIGH_QUALITY -> Icons.Rounded.CheckCircle
                            AcousticVerdict.SUSPECTED_UPSCALED -> Icons.Rounded.WarningAmber
                            AcousticVerdict.TRANSCODED_LOW -> Icons.Rounded.ErrorOutline
                        }

                        // Verdict Badge
                        Surface(shape = RoundedCornerShape(16.dp), color = verdictBg, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(verdictIcon, contentDescription = null, tint = verdictFg, modifier = Modifier.size(22.dp))
                                Column {
                                    Text(res.verdict.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = verdictFg)
                                    Text(res.verdict.summary, style = MaterialTheme.typography.labelSmall, color = verdictFg.copy(alpha = 0.85f))
                                }
                            }
                        }

                        // Spectrogram Canvas + Frequency Y-axis labels
                        Row(
                            modifier = Modifier.fillMaxWidth().height(168.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.width(34.dp).height(168.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End,
                            ) {
                                val topKhz = nyquistHz / 1000
                                Text("${topKhz}k", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${(topKhz * 0.66f).toInt()}k", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${(topKhz * 0.33f).toInt()}k", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("0", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(168.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black),
                            ) {
                                val dash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
                                val cutoffLineColor = MaterialTheme.colorScheme.tertiary
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width.toInt().coerceAtLeast(1)
                                    val h = size.height.toInt().coerceAtLeast(1)
                                    clipRect(right = size.width * revealFraction.value) {
                                        drawImage(
                                            image = imageBitmap,
                                            dstOffset = IntOffset.Zero,
                                            dstSize = IntSize(w, h),
                                        )
                                    }
                                    val cutY = size.height * (1f - cutoffFrac)
                                    drawLine(
                                        color = cutoffLineColor.copy(alpha = 0.9f),
                                        start = Offset(0f, cutY),
                                        end = Offset(size.width, cutY),
                                        strokeWidth = 2f,
                                        pathEffect = dash,
                                    )
                                }
                            }
                        }

                        // Compact window / axis footer
                        Row(modifier = Modifier.fillMaxWidth().padding(start = 40.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(String.format(Locale.US, "%.0fs", res.analyzedStartSec), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                if (res.usedRustFft) "Rust 1024-pt Hann FFT" else "Kotlin FFT fallback",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(String.format(Locale.US, "%.0fs", res.analyzedStartSec + res.analyzedDurationSec), style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        // Technical readout pills
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AuditMetricRow("Est. Cutoff", String.format(Locale.US, "%.1f kHz", res.estimatedCutoffHz / 1000f))
                                AuditMetricRow("Format", "${res.codec} · ${res.sampleRateHz} Hz · ${res.bitDepth}-bit · ${res.channels}ch")
                                if (res.bitrateKbps > 0) AuditMetricRow("Bitrate", "${res.bitrateKbps} kbps")
                                AuditMetricRow("Crest Factor", String.format(Locale.US, "%.1f dB", res.dynamicRangeDb))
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

@Composable
private fun AuditMetricRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
    }
}
