package com.aria.music.ui.screens.audiolab

import android.content.Context
import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.aria.music.audio.DeviceAudioProfileStore
import com.aria.music.audio.OutputDeviceClass
import com.aria.music.audio.ParametricEqParser
import com.aria.music.audio.ParametricEqProfile
import com.aria.music.models.AriaSettings
import com.aria.music.nativecore.RustCore
import com.aria.music.playback.detectAudioOutputRoute
import com.aria.music.ui.components.M3EBadgeIconTile
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.motion.AriaAmbientHeaderAura
import com.aria.music.ui.motion.AriaPulseDot
import com.aria.music.ui.motion.M3EAudioReactivePolygonHalo
import com.aria.music.ui.motion.ariaEntrance
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlin.math.log10

/**
 * Dedicated Pro Audio Lab console inspired by Sora (`ui/screens/audiolab`):
 * - Live stereo L/R RMS & peak meters + approximate LUFS + 16-bar Rust FFT spectrum
 * - Pro Rust FX Rack (8D Orbit, Stereo Stage Width, Tube Warmth, Bus Compressor)
 * - AutoEQ / Parametric EQ (up to 10 arbitrary PK/LSC/HSC biquads) importer & presets
 * - Per-Device EQ & DSP Profiles (Speaker, Wired, Bluetooth, USB DAC)
 */
@Composable
fun AudioLabScreen(
    settings: AriaSettings,
    isPlaying: Boolean,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onSetProFx: (eightDSpeed: Int, stageWidthPct: Int, tubeWarmth: Int, compAmount: Int) -> Unit,
    onSetPeqEnabled: (Boolean) -> Unit,
    onSavePeqProfile: (ParametricEqProfile?) -> Unit,
    onSaveDeviceProfile: (OutputDeviceClass) -> Unit,
    onApplyDeviceProfile: (OutputDeviceClass) -> Unit,
    onToggleAutoSwitchDeviceProfile: (Boolean) -> Unit,
    onSetBitPerfect: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val route = remember(context) { detectAudioOutputRoute(context) }
    val activeDeviceClass = remember(route) { OutputDeviceClass.fromRoute(route) }
    val savedProfiles = remember(settings.deviceAudioProfilesJson) {
        DeviceAudioProfileStore.decode(settings.deviceAudioProfilesJson)
    }
    val peqProfile = remember(settings.peqProfileJson) {
        if (settings.peqProfileJson.isBlank()) null
        else runCatching { Json.decodeFromString(ParametricEqProfile.serializer(), settings.peqProfileJson) }.getOrNull()
    }

    var showAutoEqDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val errorColor = MaterialTheme.colorScheme.error
    val motionEnabled = LocalExpressiveMotionEnabled.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }

    var rmsL by remember { mutableFloatStateOf(0f) }
    var rmsR by remember { mutableFloatStateOf(0f) }
    var peakL by remember { mutableFloatStateOf(0f) }
    var peakR by remember { mutableFloatStateOf(0f) }
    val spectrum = remember { FloatArray(16) }
    var specTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying, motionEnabled, powerSave, lifecycleState) {
        if (!RustCore.isAvailable || !isPlaying || !motionEnabled || powerSave ||
            !lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
        ) return@LaunchedEffect
        val m = FloatArray(4)
        val rawSpec = FloatArray(16)
        while (true) {
            if (RustCore.getStereoMeters(m)) {
                rmsL = if (m[0] > rmsL) m[0] else rmsL * 0.78f + m[0] * 0.22f
                rmsR = if (m[1] > rmsR) m[1] else rmsR * 0.78f + m[1] * 0.22f
                peakL = if (m[2] > peakL) m[2] else peakL * 0.85f + m[2] * 0.15f
                peakR = if (m[3] > peakR) m[3] else peakR * 0.85f + m[3] * 0.15f
            }
            if (RustCore.computeSpectrum(rawSpec)) {
                for (i in 0 until 16) {
                    val t = rawSpec[i].coerceIn(0f, 1f)
                    spectrum[i] = if (t > spectrum[i]) t else spectrum[i] * 0.78f + t * 0.22f
                }
                specTick++
            }
            delay(40L)
        }
    }

    val meanSq = ((rmsL * rmsL) + (rmsR * rmsR)) * 0.5f
    val approxLufs = if (meanSq > 1e-6f) (-0.691 + 10.0 * log10(meanSq.toDouble())).coerceIn(-70.0, 0.0) else -70.0
    val fxEnabled = !settings.bitPerfectMode

    Box(modifier = Modifier.fillMaxSize()) {
        AriaAmbientHeaderAura(
            primaryColor = primary,
            secondaryColor = tertiary,
            height = 220.dp,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "lab_header", contentType = "header") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.ariaEntrance(0).fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Audio Lab", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        if (RustCore.isAvailable) "Native Rust DSP · Zero-allocation engine" else "Fallback Android audio effects",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = onOpenEqualizer, shape = CircleShape) {
                    Icon(Icons.Rounded.GraphicEq, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("EQ")
                }
            }
        }

        if (settings.bitPerfectMode) {
            item(key = "bp_banner") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bit-Perfect bypass active", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Meters stay live (read-only); disable Bit-Perfect to engage Audio Lab DSP.", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { onSetBitPerfect(false) }) { Text("Exit") }
                    }
                }
            }
        }

        // 1. Live Rust Signal Meters
        item(key = "meters", contentType = "card") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.ariaEntrance(1).fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                M3EAudioReactivePolygonHalo(
                                    shape = M3EShapes.softBurst,
                                    color = primary,
                                    playing = isPlaying,
                                    modifier = Modifier.size(42.dp),
                                )
                                M3EBadgeIconTile(Icons.Rounded.GraphicEq, M3EShapes.softBurst, size = 34.dp, iconSize = 18.dp)
                            }
                            Text("Live Signal Meters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            String.format(java.util.Locale.US, "≈ %.1f LUFS", approxLufs),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = primary,
                        )
                    }
                    StereoMeterRow("L", rmsL, peakL, primary, errorColor)
                    StereoMeterRow("R", rmsR, peakR, tertiary, errorColor)
                    Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                        @Suppress("UNUSED_EXPRESSION")
                        specTick
                        val gap = 4.dp.toPx()
                        val barW = (size.width - gap * 15f) / 16f
                        for (i in 0 until 16) {
                            val h = (spectrum[i] * size.height).coerceAtLeast(3.dp.toPx())
                            drawRoundRect(
                                color = if (i % 2 == 0) primary else tertiary,
                                topLeft = Offset(i * (barW + gap), size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                            )
                        }
                    }
                }
            }
        }

        // 2. Pro Rust FX Rack (8D Orbit, Stage Width, Tube Warmth, Compressor)
        item(key = "fx_rack", contentType = "card") {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.ariaEntrance(2).fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        M3EBadgeIconTile(Icons.Rounded.Tune, M3EShapes.clover4, size = 34.dp, iconSize = 18.dp)
                        Text("Pro FX Rack (Rust)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    LabSliderRow("8D Orbit panning", if (settings.eightDSpeed == 0) "Off" else "${settings.eightDSpeed / 10}%", settings.eightDSpeed.toFloat(), 0f..1000f, fxEnabled) {
                        onSetProFx(it.toInt(), settings.stageWidthPct, settings.tubeWarmth, settings.compAmount)
                    }
                    LabSliderRow("Stereo stage width", "${settings.stageWidthPct}%", settings.stageWidthPct.toFloat(), 0f..200f, fxEnabled) {
                        onSetProFx(settings.eightDSpeed, it.toInt(), settings.tubeWarmth, settings.compAmount)
                    }
                    LabSliderRow("Tube warmth (saturation)", "${settings.tubeWarmth / 10}%", settings.tubeWarmth.toFloat(), 0f..1000f, fxEnabled) {
                        onSetProFx(settings.eightDSpeed, settings.stageWidthPct, it.toInt(), settings.compAmount)
                    }
                    LabSliderRow("RMS bus compressor", "${settings.compAmount / 10}%", settings.compAmount.toFloat(), 0f..1000f, fxEnabled) {
                        onSetProFx(settings.eightDSpeed, settings.stageWidthPct, settings.tubeWarmth, it.toInt())
                    }
                    TextButton(
                        onClick = { onSetProFx(0, 100, 0, 0) },
                        enabled = fxEnabled,
                        modifier = Modifier.align(Alignment.End),
                    ) { Text("Reset rack") }
                }
            }
        }

        // 3. Parametric EQ & AutoEQ Import
        item(key = "peq_card", contentType = "card") {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.ariaEntrance(3).fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Parametric EQ (AutoEQ)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                peqProfile?.let { "${it.name} · ${it.bands.size} bands · preamp ${it.preampCb / 10f} dB" }
                                    ?: "Up to 10 PK / LSC / HSC biquads in Rust",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = settings.peqEnabled && fxEnabled, onCheckedChange = onSetPeqEnabled, enabled = fxEnabled && peqProfile != null)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ParametricEqParser.builtInPresets, key = { it.name }) { preset ->
                            Surface(
                                shape = CircleShape,
                                color = if (peqProfile?.name == preset.name) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                onClick = {
                                    onSavePeqProfile(preset)
                                    onSetPeqEnabled(true)
                                },
                            ) {
                                Text(preset.name, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                            }
                        }
                    }
                    if (peqProfile != null) {
                        peqProfile.bands.take(6).forEach { b ->
                            Text(
                                "${b.typeLabel}  ${b.freqHz} Hz  ${String.format(java.util.Locale.US, "%+.1f", b.gainDb)} dB  Q ${String.format(java.util.Locale.US, "%.2f", b.q)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (peqProfile.bands.size > 6) {
                            Text("+ ${peqProfile.bands.size - 6} more bands", style = MaterialTheme.typography.labelSmall, color = primary)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val eqSrc = remember { MutableInteractionSource() }
                        Button(
                            onClick = { showAutoEqDialog = true },
                            shape = CircleShape,
                            interactionSource = eqSrc,
                            modifier = Modifier.m3ePressSquish(eqSrc, pressedScale = 0.94f),
                        ) {
                            Icon(Icons.Rounded.Tune, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import AutoEQ")
                        }
                        if (peqProfile != null) {
                            OutlinedButton(onClick = { onSavePeqProfile(null); onSetPeqEnabled(false) }, shape = CircleShape) {
                                Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Clear")
                            }
                        }
                    }
                }
            }
        }

        // 4. Per-Device Audio Profiles
        item(key = "device_profiles", contentType = "card") {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.ariaEntrance(4).fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Per-Device Profiles", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Active output: ${route.label} (${activeDeviceClass.label})", style = MaterialTheme.typography.bodySmall, color = primary)
                        }
                        Switch(checked = settings.autoSwitchDeviceProfile, onCheckedChange = onToggleAutoSwitchDeviceProfile)
                    }
                    OutputDeviceClass.entries.forEach { dc ->
                        val icon = when (dc) {
                            OutputDeviceClass.USB -> Icons.Rounded.Usb
                            OutputDeviceClass.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                            OutputDeviceClass.WIRED -> Icons.Rounded.Headphones
                            OutputDeviceClass.SPEAKER -> Icons.Rounded.Speaker
                        }
                        val hasSaved = savedProfiles.containsKey(dc.key)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, null, tint = if (dc == activeDeviceClass) primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dc.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(if (hasSaved) "Saved profile ready" else "Not saved yet", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (hasSaved) {
                                val applySrc = remember { MutableInteractionSource() }
                                TextButton(
                                    onClick = { onApplyDeviceProfile(dc) },
                                    interactionSource = applySrc,
                                    modifier = Modifier.m3ePressSquish(applySrc, pressedScale = 0.92f),
                                ) { Text("Apply") }
                            }
                            val saveSrc = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = { onSaveDeviceProfile(dc) },
                                interactionSource = saveSrc,
                                modifier = Modifier.size(40.dp).m3ePressSquish(saveSrc, pressedScale = 0.86f),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = "Save current DSP to ${dc.label}", tint = primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAutoEqDialog) {
        AlertDialog(
            onDismissRequest = { showAutoEqDialog = false },
            title = { Text("Import AutoEQ / APO Text") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste Parametric EQ lines from AutoEQ or SquigLink (up to 10 PK / LSC / HSC bands).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = null },
                        placeholder = { Text("Preamp: -4.2 dB\nFilter 1: ON LSC Fc 105 Hz Gain 4.0 dB Q 0.71") },
                        minLines = 5,
                        isError = importError != null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    importError?.let { Text(it, color = errorColor, style = MaterialTheme.typography.labelSmall) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        ParametricEqParser.parse(importText, "Custom AutoEQ")
                            .onSuccess { profile ->
                                onSavePeqProfile(profile)
                                onSetPeqEnabled(true)
                                showAutoEqDialog = false
                            }
                            .onFailure { err ->
                                importError = err.message ?: "Parse failed"
                            }
                    },
                ) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showAutoEqDialog = false }) { Text("Cancel") } },
        )
    }
    }
}

@Composable
private fun StereoMeterRow(
    channel: String,
    rms: Float,
    peak: Float,
    fillColor: androidx.compose.ui.graphics.Color,
    clipColor: androidx.compose.ui.graphics.Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(channel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(12.dp))
        Canvas(modifier = Modifier.weight(1f).height(8.dp)) {
            drawRoundRect(
                color = fillColor.copy(alpha = 0.16f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
            val w = (rms.coerceIn(0f, 1f) * size.width)
            if (w > 1f) {
                drawRoundRect(
                    color = fillColor,
                    size = Size(w, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }
            val px = (peak.coerceIn(0f, 1f) * size.width).coerceAtLeast(0f)
            drawRoundRect(
                color = if (peak > 0.96f) clipColor else fillColor,
                topLeft = Offset((px - 2.dp.toPx()).coerceAtLeast(0f), 0f),
                size = Size(3.dp.toPx(), size.height),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            )
        }
        AriaPulseDot(
            color = if (peak > 0.96f) clipColor else fillColor,
            active = peak > 0.96f,
            dotSize = 7.dp,
        )
    }
}

@Composable
private fun LabSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, enabled = enabled)
    }
}
