package com.aria.music.ui.screens.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aria.music.models.AriaSettings
import com.aria.music.models.EqualizerPreset
import com.aria.music.nativecore.RustCore

private val BandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")

/** Interactive Material 3 Expressive Equalizer with smooth Canvas frequency curve. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEffectsSheet(
    settings: AriaSettings,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val primary = MaterialTheme.colorScheme.primary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outlineVariant

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Equalizer & Audio FX", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (RustCore.isAvailable) "Rust DSP · Lock-free zero-copy biquad + limiter"
                        else "Hardware DSP curve + Bass & Spatializer",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (RustCore.isAvailable) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.eqEnabled, onCheckedChange = onToggleEnabled)
            }

            // Exact cascaded biquad frequency response curve evaluated in Rust (fallback to smooth Bézier)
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
                    .height(140.dp),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                ) {
                    val midY = size.height / 2f
                    // Grid lines
                    drawLine(outline.copy(alpha = 0.45f), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.5f)
                    drawLine(outline.copy(alpha = 0.25f), Offset(0f, size.height * 0.2f), Offset(size.width, size.height * 0.2f), strokeWidth = 1f)
                    drawLine(outline.copy(alpha = 0.25f), Offset(0f, size.height * 0.8f), Offset(size.width, size.height * 0.8f), strokeWidth = 1f)

                    cachedCurve.reset()
                    cachedFill.reset()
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

            // Bass Boost & Virtualizer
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
            Spacer(Modifier.height(4.dp))
        }
    }
}
