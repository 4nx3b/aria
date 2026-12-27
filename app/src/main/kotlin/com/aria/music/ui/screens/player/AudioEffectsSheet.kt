package com.aria.music.ui.screens.player

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PowerManager
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.aria.music.constants.CrossfeedPreset
import com.aria.music.models.AriaSettings
import com.aria.music.models.EqualizerPreset
import com.aria.music.nativecore.RustCore
import com.aria.music.ui.motion.AriaPulseDot
import com.aria.music.ui.motion.AriaSheenBorder
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import kotlinx.coroutines.delay

private val Band5Labels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")
private val Band10Labels = listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1k", "2k", "4k", "8k", "16k")

/**
 * Interactive Material 3 Expressive Equalizer & Native Rust DSP Sheet:
 * - Bit-Perfect bypass indicator with one-tap disable
 * - Exact 5-band or 10-band cascaded biquad response curve evaluated in Rust
 * - Live zero-alloc 16-bar Rust FFT spectrum analyzer + RMS/Peak VU meter
 * - Curated presets, Reset Flat, JSON Copy/Import, Bass Boost, Spatializer,
 *   BS.2B Bauer Crossfeed (+ Speaker Angle), and Schroeder Room Reverb
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEffectsSheet(
    settings: AriaSettings,
    isPlaying: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleTenBand: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onResetFlat: () -> Unit,
    onImportEqJson: (String) -> Boolean,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onReverbChange: (Int) -> Unit,
    onSelectCrossfeed: (CrossfeedPreset) -> Unit,
    onSpeakerAngleChange: (Int) -> Unit,
    onSetBitPerfect: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outlineVariant
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }

    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    val liveFft = remember { FloatArray(16) }
    var spectrumVersion by remember { mutableStateOf(0) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var peakLevel by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, motionEnabled, powerSave, lifecycleState, settings.spectrumVisualizerEnabled) {
        val runMeters = RustCore.isAvailable && isPlaying && motionEnabled && !powerSave &&
            lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
        if (!runMeters) return@LaunchedEffect
        val raw = FloatArray(16)
        while (true) {
            if (settings.spectrumVisualizerEnabled && RustCore.computeSpectrum(raw)) {
                for (i in 0 until 16) {
                    val target = raw[i].coerceIn(0f, 1f)
                    liveFft[i] = if (target > liveFft[i]) target else liveFft[i] * 0.78f + target * 0.22f
                }
                spectrumVersion++
            }
            val r = RustCore.getRms()
            val p = RustCore.getPeak()
            rmsLevel = if (r > rmsLevel) r else rmsLevel * 0.80f + r * 0.20f
            peakLevel = if (p > peakLevel) p else peakLevel * 0.86f + p * 0.14f
            delay(40L) // ~25 fps calm fluid meters, minimal CPU
        }
    }

    val activeLevels = if (settings.eqTenBand) settings.eq10BandLevels else settings.eqBandLevels
    val activeLabels = if (settings.eqTenBand) Band10Labels else Band5Labels
    val bandCount = if (settings.eqTenBand) 10 else 5
    val dspInteractive = settings.eqEnabled && !settings.bitPerfectMode

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Equalizer & Audio FX", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            settings.bitPerfectMode -> "Bit-Perfect active · All DSP bypassed"
                            RustCore.isAvailable -> "Rust DSP · ${bandCount}-band biquad, crossfeed & reverb"
                            else -> "Hardware DSP curve + Bass & Spatializer"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (settings.bitPerfectMode) secondary else if (RustCore.isAvailable) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.eqEnabled && !settings.bitPerfectMode, onCheckedChange = onToggleEnabled)
            }

            // Bit-Perfect active notice banner
            if (settings.bitPerfectMode) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(20.dp))
                        Text(
                            "Bit-Perfect bypasses EQ, crossfeed, reverb, normalization & transitions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onSetBitPerfect(false) }) { Text("Exit") }
                    }
                }
            }

            // Live Rust FFT Spectrum + RMS/Peak VU Meter
            if (RustCore.isAvailable) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = surfaceHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AriaSheenBorder(
                            accentColor = primary,
                            cornerRadius = 20.dp,
                            active = isPlaying && dspInteractive,
                            modifier = Modifier.matchParentSize(),
                        )
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                        if (settings.spectrumVisualizerEnabled) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                @Suppress("UNUSED_EXPRESSION")
                                spectrumVersion
                                val count = 16
                                val gap = 5.dp.toPx()
                                val barW = (size.width - gap * (count - 1)) / count
                                for (i in 0 until count) {
                                    val frac = liveFft[i].coerceIn(0.06f, 1f)
                                    val h = size.height * frac
                                    val x = i * (barW + gap)
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(listOf(primary, secondary)),
                                        topLeft = Offset(x, size.height - h),
                                        size = Size(barW, h),
                                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("RMS / PEAK", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(outline.copy(alpha = 0.25f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = peakLevel.coerceIn(0f, 1f)
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                        .background(if (peakLevel > 0.94f) errorColor else secondary.copy(alpha = 0.45f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = rmsLevel.coerceIn(0f, 1f)
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                        .background(primary),
                                )
                            }
                            AriaPulseDot(
                                color = if (peakLevel > 0.96f) errorColor else primary,
                                active = peakLevel > 0.96f,
                                dotSize = 7.dp,
                            )
                        }
                    }
                    }
                }
            }

            // Mode switcher (5-Band / 10-Band) + Reset + Copy/Import EQ JSON
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(false to "5-Band", true to "10-Band").forEach { (ten, label) ->
                        val selected = settings.eqTenBand == ten
                        Surface(
                            shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else surfaceHigh,
                            onClick = { onToggleTenBand(ten) },
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = {
                            val json = """{"bands":$bandCount,"levelsMb":[${(0 until bandCount).joinToString(",") { activeLevels.getOrElse(it) { 0 }.toString() }}]}"""
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Aria EQ Preset", json))
                            Toast.makeText(context, "EQ curve copied as JSON", Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Copy", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = { importText = ""; importError = null; showImportDialog = true }) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Import", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onResetFlat) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Exact cascaded biquad frequency response curve evaluated in Rust
            val rustCurveDb = remember(activeLevels, bandCount, settings.bassBoostStrength) {
                val bands = IntArray(bandCount) { idx -> activeLevels.getOrElse(idx) { 0 } }
                RustCore.evaluateEqCurveEx(bandCount, bands, settings.bassBoostStrength, 48_000, 64)
            }
            val cachedCurve = remember { Path() }
            val cachedFill = remember { Path() }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = surfaceHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    val midY = size.height / 2f
                    drawLine(outline.copy(alpha = 0.45f), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.5f)
                    drawLine(outline.copy(alpha = 0.25f), Offset(0f, size.height * 0.2f), Offset(size.width, size.height * 0.2f), strokeWidth = 1f)
                    drawLine(outline.copy(alpha = 0.25f), Offset(0f, size.height * 0.8f), Offset(size.width, size.height * 0.8f), strokeWidth = 1f)

                    cachedCurve.rewind()
                    cachedFill.rewind()
                    val lastX: Float
                    val firstX = 0f
                    if (rustCurveDb != null && rustCurveDb.size > 1) {
                        rustCurveDb.forEachIndexed { idx, db ->
                            val x = (idx.toFloat() / rustCurveDb.lastIndex.toFloat()) * size.width
                            val norm = (db / 16f).coerceIn(-1f, 1f)
                            val y = midY - norm * (size.height * 0.44f)
                            if (idx == 0) cachedCurve.moveTo(x, y) else cachedCurve.lineTo(x, y)
                        }
                        lastX = size.width
                    } else {
                        val levels = activeLevels.take(bandCount).ifEmpty { List(bandCount) { 0 } }
                        val points = levels.mapIndexed { idx, mb ->
                            val x = (idx.toFloat() / (levels.lastIndex.coerceAtLeast(1))) * size.width
                            val norm = (mb.toFloat() / 1500f).coerceIn(-1f, 1f)
                            val y = midY - norm * (size.height * 0.42f)
                            Offset(x, y)
                        }
                        cachedCurve.moveTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cachedCurve.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                        lastX = points.last().x
                    }
                    cachedFill.addPath(cachedCurve)
                    cachedFill.lineTo(lastX, size.height)
                    cachedFill.lineTo(firstX, size.height)
                    cachedFill.close()
                    val activeColor = if (dspInteractive) primary else primary.copy(alpha = 0.35f)
                    drawPath(
                        path = cachedFill,
                        brush = Brush.verticalGradient(listOf(activeColor.copy(alpha = 0.35f), activeColor.copy(alpha = 0.02f))),
                    )
                    if (dspInteractive) {
                        drawPath(
                            path = cachedCurve,
                            color = activeColor.copy(alpha = 0.22f),
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    drawPath(
                        path = cachedCurve,
                        color = activeColor,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }

            // Preset chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(EqualizerPreset.defaults, key = { it.id }) { preset ->
                    val selected = settings.eqPresetId == preset.id
                    Surface(
                        shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else surfaceHigh,
                        onClick = { onSelectPreset(preset) },
                    ) {
                        Text(
                            preset.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            // 5-band or 10-band sliders
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                (0 until bandCount).forEach { idx ->
                    val valueMb = activeLevels.getOrElse(idx) { 0 }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            activeLabels[idx],
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(0.18f),
                        )
                        Slider(
                            value = valueMb.toFloat(),
                            onValueChange = { onBandLevelChange(idx, it.toInt()) },
                            valueRange = -1500f..1500f,
                            enabled = dspInteractive,
                            modifier = Modifier.weight(0.64f),
                        )
                        Text(
                            "${if (valueMb >= 0) "+" else ""}${valueMb / 100}dB",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.weight(0.18f),
                        )
                    }
                }
            }

            // Bass Boost & Spatializer
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bass boost (${settings.bassBoostStrength / 10}%)", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                    Slider(
                        value = settings.bassBoostStrength.toFloat(),
                        onValueChange = { onBassBoostChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = dspInteractive,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Spatializer (${settings.virtualizerStrength / 10}%)", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                    Slider(
                        value = settings.virtualizerStrength.toFloat(),
                        onValueChange = { onVirtualizerChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = dspInteractive,
                    )
                }
            }

            // Zero-alloc Rust Schroeder Room Reverb
            if (RustCore.isAvailable) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Room reverb (${settings.reverbStrength / 10}%)", style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"))
                    Slider(
                        value = settings.reverbStrength.toFloat(),
                        onValueChange = { onReverbChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = dspInteractive,
                    )
                }

                // BS.2B Bauer Stereo Crossfeed (ArchiveTune port)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = surfaceHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Headphones, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                            Column {
                                Text("BS.2B Crossfeed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(settings.crossfeedPreset.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CrossfeedPreset.entries, key = { it.name }) { preset ->
                                val selected = !settings.bitPerfectMode && settings.crossfeedPreset == preset
                                Surface(
                                    shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    onClick = { onSelectCrossfeed(preset) },
                                ) {
                                    Text(
                                        preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                        if (!settings.bitPerfectMode && settings.crossfeedPreset == CrossfeedPreset.SPEAKER) {
                            Column {
                                Text(
                                    "Virtual speaker angle: ${settings.crossfeedSpeakerAngle}°",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                )
                                Slider(
                                    value = settings.crossfeedSpeakerAngle.toFloat(),
                                    onValueChange = { onSpeakerAngleChange(it.toInt()) },
                                    valueRange = 30f..180f,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import EQ JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste an Aria EQ preset JSON (or comma-separated millibel offsets).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = null },
                        placeholder = { Text("{\"bands\":5,\"levelsMb\":[300,100,0,100,200]}") },
                        isError = importError != null,
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    importError?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = errorColor) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (onImportEqJson(importText)) {
                            showImportDialog = false
                        } else {
                            importError = "Expected 5 or 10 integer millibel values (-1500..1500)."
                        }
                    },
                ) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } },
        )
    }
}
