package com.aria.music.modules

import com.aria.music.models.AriaSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Safe portable JSON Theme + Player Layout + DSP Preset Pack importer/exporter.
 * Replaces arbitrary dynamic DEX loading (`modules`) and external proprietary social
 * servers (`muzo`) with a zero-execution, strictly validated configuration bundle.
 */
@Serializable
data class SafePresetPack(
    val packName: String = "Aria Preset Pack",
    val version: Int = 1,
    val appFont: String,
    val themeMode: String,
    val seedColorArgb: Int,
    val amoledDark: Boolean,
    val playerStyle: String,
    val playerBackdropStyle: String,
    val seekBarStyle: String,
    val artworkRadiusDp: Int,
    val crossfeedPreset: String,
    val eqEnabled: Boolean,
    val eqTenBand: Boolean,
    val eqBandLevels: List<Int>,
    val eq10BandLevels: List<Int>,
    val eightDSpeed: Int,
    val stageWidthPct: Int,
    val tubeWarmth: Int,
    val compAmount: Int,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

        fun fromSettings(settings: AriaSettings, name: String = "My Aria Setup"): String =
            json.encodeToString(
                serializer(),
                SafePresetPack(
                    packName = name,
                    appFont = settings.appFont.name,
                    themeMode = settings.themeMode.name,
                    seedColorArgb = settings.seedColorArgb,
                    amoledDark = settings.amoledDark,
                    playerStyle = settings.playerStyle.name,
                    playerBackdropStyle = settings.playerBackdropStyle.name,
                    seekBarStyle = settings.seekBarStyle.name,
                    artworkRadiusDp = settings.artworkRadiusDp,
                    crossfeedPreset = settings.crossfeedPreset.name,
                    eqEnabled = settings.eqEnabled,
                    eqTenBand = settings.eqTenBand,
                    eqBandLevels = settings.eqBandLevels,
                    eq10BandLevels = settings.eq10BandLevels,
                    eightDSpeed = settings.eightDSpeed,
                    stageWidthPct = settings.stageWidthPct,
                    tubeWarmth = settings.tubeWarmth,
                    compAmount = settings.compAmount,
                ),
            )

        fun decode(raw: String): Result<SafePresetPack> = runCatching {
            json.decodeFromString(serializer(), raw)
        }
    }
}
