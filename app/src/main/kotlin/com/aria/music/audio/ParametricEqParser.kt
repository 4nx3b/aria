package com.aria.music.audio

import kotlinx.serialization.Serializable

@Serializable
data class PeqBand(
    val type: Int, // 0 = Peaking (PK), 1 = Low Shelf (LSC/LS), 2 = High Shelf (HSC/HS)
    val freqHz: Int,
    val gainCb: Int, // centibels (-180..+180 => -18.0..+18.0 dB)
    val qX100: Int, // Q * 100 (10..2000 => 0.10..20.00)
) {
    val typeLabel: String
        get() = when (type) {
            1 -> "LSC"
            2 -> "HSC"
            else -> "PK"
        }

    val gainDb: Float get() = gainCb / 10f
    val q: Float get() = qX100 / 100f
}

@Serializable
data class ParametricEqProfile(
    val name: String = "Custom PEQ",
    val preampCb: Int = 0, // centibels (-180..+120)
    val bands: List<PeqBand> = emptyList(),
)

/**
 * AutoEQ / SquigLink / Equalizer APO Parametric EQ parser inspired by Sora
 * (`eq/data/ParametricEQParser.kt`, `eq/autoeq/AutoEqFitter.kt`).
 *
 * Accepts standard lines such as:
 *   Preamp: -4.2 dB
 *   Filter 1: ON PK Fc 105 Hz Gain 2.4 dB Q 0.70
 *   Filter 2: ON LSC Fc 80 Hz Gain 3.0 dB Q 0.71
 */
object ParametricEqParser {
    private val PREAMP_RE = Regex("""Preamp:\s*(-?\d+(?:\.\d+)?)\s*dB""", RegexOption.IGNORE_CASE)
    private val FILTER_RE = Regex(
        """Filter\s*\d*:\s*ON\s+(PK|LSC|LS|HSC|HS)\s+Fc\s+(\d+(?:\.\d+)?)\s*Hz\s+Gain\s+(-?\d+(?:\.\d+)?)\s*dB(?:\s+Q\s+(\d+(?:\.\d+)?))?""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(rawText: String, name: String = "Imported AutoEQ"): Result<ParametricEqProfile> = runCatching {
        val preampDb = PREAMP_RE.find(rawText)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
        val bands = mutableListOf<PeqBand>()
        for (match in FILTER_RE.findAll(rawText)) {
            if (bands.size >= 10) break
            val typeStr = match.groupValues[1].uppercase()
            val type = when {
                typeStr.startsWith("LS") -> 1
                typeStr.startsWith("HS") -> 2
                else -> 0
            }
            val fc = match.groupValues[2].toFloatOrNull()?.toInt()?.coerceIn(20, 20_000) ?: continue
            val gainCb = ((match.groupValues[3].toFloatOrNull() ?: 0f) * 10f).toInt().coerceIn(-180, 180)
            val qX100 = ((match.groupValues[4].toFloatOrNull() ?: 1.0f) * 100f).toInt().coerceIn(10, 2000)
            bands.add(PeqBand(type = type, freqHz = fc, gainCb = gainCb, qX100 = qX100))
        }
        if (bands.isEmpty()) {
            error("No valid AutoEQ 'Filter: ON PK/LSC/HSC Fc ... Hz Gain ... dB Q ...' lines found.")
        }
        ParametricEqProfile(
            name = name,
            preampCb = (preampDb * 10f).toInt().coerceIn(-180, 120),
            bands = bands,
        )
    }

    fun formatAsText(profile: ParametricEqProfile): String = buildString {
        appendLine("Preamp: ${String.format(java.util.Locale.US, "%.1f", profile.preampCb / 10f)} dB")
        profile.bands.forEachIndexed { idx, b ->
            appendLine(
                "Filter ${idx + 1}: ON ${b.typeLabel} Fc ${b.freqHz} Hz Gain " +
                    "${String.format(java.util.Locale.US, "%.1f", b.gainDb)} dB Q " +
                    String.format(java.util.Locale.US, "%.2f", b.q),
            )
        }
    }.trim()

    val builtInPresets: List<ParametricEqProfile> = listOf(
        ParametricEqProfile(
            name = "Harman Sub-Bass",
            preampCb = -40,
            bands = listOf(
                PeqBand(1, 105, 40, 71),
                PeqBand(0, 280, -15, 110),
                PeqBand(0, 1800, 15, 140),
                PeqBand(2, 9500, 20, 71),
            ),
        ),
        ParametricEqProfile(
            name = "Vocal Clarity",
            preampCb = -25,
            bands = listOf(
                PeqBand(1, 120, -15, 71),
                PeqBand(0, 1100, 25, 120),
                PeqBand(0, 3200, 30, 180),
                PeqBand(2, 10000, 15, 71),
            ),
        ),
        ParametricEqProfile(
            name = "Airy Open-Back",
            preampCb = -35,
            bands = listOf(
                PeqBand(1, 75, 35, 71),
                PeqBand(0, 4000, -10, 200),
                PeqBand(2, 11000, 30, 71),
            ),
        ),
    )
}
