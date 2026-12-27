package com.aria.music.ui.screens.player

import android.content.Context
import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.aria.music.models.AriaSettings
import com.aria.music.models.EqualizerPreset
import com.aria.music.nativecore.RustCore
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import kotlinx.coroutines.delay

private val BandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")

/**
 * Interactive Material 3 Expressive Equalizer & Native Rust DSP Sheet:
 * - Exact cascaded biquad response curve evaluated in Rust
 * - Live zero-alloc 16-bar Rust FFT spectrum analyzer + RMS/Peak VU meter
 * - 5-band sliders, curated presets, Bass Boost, Spatializer, and Schroeder Room Reverb
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEffectsSheet(
    settings: AriaSettings,
    isPlaying: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onReverbChange: (Int) -> Unit,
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
                    // Fast attack, smooth exponential decay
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
                Column {
                    Text("Equalizer & Audio FX", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (RustCore.isAvailable) "Rust DSP · Lock-free biquad, reverb & limiter"
                        else "Hardware DSP curve + Bass & Spatializer",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (RustCore.isAvailable) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.eqEnabled, onCheckedChange = onToggleEnabled)
            }

            // Live Rust FFT Spectrum + RMS/Peak VU Meter
            if (RustCore.isAvailable) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = surfaceHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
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
                            if (peakLevel > 0.96f) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(errorColor))
                            }
                        }
                    }
                }
            }

            // Exact cascaded biquad frequency response curve evaluated in Rust
            val rustCurveDb = remember(settings.eqBandLevels, settings.bassBoostStrength) {
                val bands = IntArray(5) { idx -> settings.eqBandLevels.getOrElse(idx) { 0 } }
                RustCore.evaluateEqCurve(bands, settings.bassBoostStrength, 48_000, 48)
            }
            val cachedCurve = remember { Path() }
            val cachedFill = remember { Path() }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = surfaceHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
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
                        val levels = settings.eqBandLevels.take(5).ifEmpty { listOf(0, 0, 0, 0, 0) }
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
                    val activeColor = if (settings.eqEnabled) primary else primary.copy(alpha = 0.35f)
                    drawPath(
                        path = cachedFill,
                        brush = Brush.verticalGradient(listOf(activeColor.copy(alpha = 0.35f), activeColor.copy(alpha = 0.02f))),
                    )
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

            // 5-band sliders
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                (0 until 5).forEach { idx ->
                    val valueMb = settings.eqBandLevels.getOrElse(idx) { 0 }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(BandLabels[idx], style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(0.18f))
                        Slider(
                            value = valueMb.toFloat(),
                            onValueChange = { onBandLevelChange(idx, it.toInt()) },
                            valueRange = -1500f..1500f,
                            enabled = settings.eqEnabled,
                            modifier = Modifier.weight(0.66f),
                        )
                        Text(
                            "${if (valueMb >= 0) "+" else ""}${valueMb / 100}dB",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(0.16f),
                        )
                    }
                }
            }

            // Bass Boost & Spatializer
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bass boost (${settings.bassBoostStrength / 10}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = settings.bassBoostStrength.toFloat(),
                        onValueChange = { onBassBoostChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = settings.eqEnabled,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Spatializer (${settings.virtualizerStrength / 10}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = settings.virtualizerStrength.toFloat(),
                        onValueChange = { onVirtualizerChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = settings.eqEnabled,
                    )
                }
            }

            // Zero-alloc Rust Schroeder Room Reverb
            if (RustCore.isAvailable) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Room reverb (${settings.reverbStrength / 10}%)", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = settings.reverbStrength.toFloat(),
                        onValueChange = { onReverbChange(it.toInt()) },
                        valueRange = 0f..1000f,
                        enabled = settings.eqEnabled,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
