package com.aria.music.audio

import com.aria.music.models.AudioOutputRoute
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

enum class OutputDeviceClass(val key: String, val label: String) {
    SPEAKER("speaker", "Speaker"),
    WIRED("wired", "Wired"),
    BLUETOOTH("bluetooth", "Bluetooth"),
    USB("usb", "USB DAC");

    companion object {
        fun fromRoute(route: AudioOutputRoute): OutputDeviceClass = when {
            route.isUsb -> USB
            route.isBluetooth -> BLUETOOTH
            route.isWired -> WIRED
            else -> SPEAKER
        }
    }
}

@Serializable
data class DeviceAudioProfile(
    val eqEnabled: Boolean = false,
    val eqTenBand: Boolean = false,
    val eqBandLevels: List<Int> = listOf(0, 0, 0, 0, 0),
    val eq10BandLevels: List<Int> = listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val reverb: Int = 0,
    val crossfeedPresetName: String = "OFF",
    val eightDSpeed: Int = 0,
    val stageWidthPct: Int = 100,
    val tubeWarmth: Int = 0,
    val compAmount: Int = 0,
    val peqEnabled: Boolean = false,
    val peqProfileJson: String = "",
)

object DeviceAudioProfileStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val mapSer = MapSerializer(String.serializer(), DeviceAudioProfile.serializer())

    fun decode(raw: String): Map<String, DeviceAudioProfile> {
        if (raw.isBlank()) return emptyMap()
        return runCatching { json.decodeFromString(mapSer, raw) }.getOrDefault(emptyMap())
    }

    fun encode(map: Map<String, DeviceAudioProfile>): String =
        runCatching { json.encodeToString(mapSer, map) }.getOrDefault("")
}
