package com.aria.music.ui.theme

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.aria.music.nativecore.RustCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.LinkedHashMap

/**
 * Artwork-derived color palette inspired by Mornye's CoverPalette:
 * detects near-grayscale covers so B&W album photos don't accidentally pick
 * a random blue hue from a tiny pixel artifact.
 */
data class ArtworkColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val deepBackground: Color,
    val midBackground: Color,
    val isGrayscale: Boolean = false,
)

object ArtworkPaletteExtractor {
    private val cache = object : LinkedHashMap<String, ArtworkColors>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkColors>?): Boolean =
            size > 48
    }

    fun getCached(url: String?): ArtworkColors? = url?.let { synchronized(cache) { cache[it] } }

    fun fromBitmap(url: String, bitmap: Bitmap): ArtworkColors {
        val scaled = if (bitmap.width > 64 || bitmap.height > 64) {
            Bitmap.createScaledBitmap(bitmap, 64, 64, true)
        } else bitmap
        // Prefer zero-allocation Rust chroma-weighted HSV quantizer (~0.1ms native pass)
        if (RustCore.isAvailable) {
            val w = scaled.width
            val h = scaled.height
            val pixels = IntArray(w * h)
            scaled.getPixels(pixels, 0, w, 0, 0, w, h)
            val rustOut = RustCore.extractArtworkPalette(pixels)
            if (rustOut != null && rustOut.size == 6) {
                val res = ArtworkColors(
                    primary = Color(rustOut[0]),
                    secondary = Color(rustOut[1]),
                    tertiary = Color(rustOut[2]),
                    deepBackground = Color(rustOut[3]),
                    midBackground = Color(rustOut[4]),
                    isGrayscale = rustOut[5] != 0,
                )
                synchronized(cache) { cache[url] = res }
                return res
            }
        }
        val palette = Palette.from(scaled).maximumColorCount(16).generate()
        val swatches = palette.swatches.sortedByDescending { it.population }
        val hsl = FloatArray(3)
        // Weighted chroma check: ignore nearly gray pixels so B&W covers stay monochrome
        var chromaticPop = 0L
        var totalPop = 0L
        for (s in swatches) {
            totalPop += s.population
            AndroidColor.colorToHSV(s.rgb, hsl)
            if (hsl[1] >= 0.14f) chromaticPop += s.population
        }
        val isGray = totalPop == 0L || (chromaticPop.toFloat() / totalPop.toFloat()) < 0.12f

        val result = if (isGray) {
            ArtworkColors(
                primary = Color(0xFFE6E6EC),
                secondary = Color(0xFFABAAB6),
                tertiary = Color(0xFF7B7A88),
                deepBackground = Color(0xFF0D0D10),
                midBackground = Color(0xFF232329),
                isGrayscale = true,
            )
        } else {
            val vib = palette.vibrantSwatch?.rgb
                ?: palette.lightVibrantSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
                ?: 0xFFFF5C8A.toInt()
            val mut = palette.mutedSwatch?.rgb
                ?: palette.darkVibrantSwatch?.rgb
                ?: vib
            val dark = palette.darkMutedSwatch?.rgb
                ?: palette.darkVibrantSwatch?.rgb
                ?: mut
            ArtworkColors(
                primary = boostLuminance(Color(vib), minL = 0.58f),
                secondary = boostLuminance(Color(mut), minL = 0.44f),
                tertiary = boostLuminance(Color(dark), minL = 0.35f),
                deepBackground = darken(Color(dark), factor = 0.22f),
                midBackground = darken(Color(mut), factor = 0.42f),
                isGrayscale = false,
            )
        }
        synchronized(cache) { cache[url] = result }
        return result
    }

    private fun boostLuminance(c: Color, minL: Float): Color {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(
            AndroidColor.argb(255, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()),
            hsv,
        )
        hsv[1] = hsv[1].coerceIn(0.32f, 0.85f)
        hsv[2] = hsv[2].coerceAtLeast(minL).coerceAtMost(0.95f)
        return Color(AndroidColor.HSVToColor(hsv))
    }

    private fun darken(c: Color, factor: Float): Color {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(
            AndroidColor.argb(255, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()),
            hsv,
        )
        hsv[1] = (hsv[1] * 0.9f).coerceAtMost(0.75f)
        hsv[2] = (hsv[2] * factor).coerceIn(0.06f, 0.36f)
        return Color(AndroidColor.HSVToColor(hsv))
    }
}

@Composable
fun rememberAnimatedArtworkColors(
    thumbnailUrl: String?,
    fallbackPrimary: Color,
    fallbackSurface: Color,
): ArtworkColors {
    val context = LocalContext.current
    var target by remember(thumbnailUrl) {
        mutableStateOf(
            ArtworkPaletteExtractor.getCached(thumbnailUrl) ?: ArtworkColors(
                primary = fallbackPrimary,
                secondary = fallbackPrimary.copy(alpha = 0.8f),
                tertiary = fallbackSurface,
                deepBackground = Color(0xFF0E0D14),
                midBackground = Color(0xFF211C2E),
            ),
        )
    }

    LaunchedEffect(thumbnailUrl) {
        if (thumbnailUrl.isNullOrBlank()) return@LaunchedEffect
        ArtworkPaletteExtractor.getCached(thumbnailUrl)?.let {
            target = it
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(thumbnailUrl)
                    .size(96, 96)
                    .allowHardware(false)
                    .build()
                val res = context.imageLoader.execute(request)
                val bmp = res.image?.toBitmap() ?: return@runCatching null
                ArtworkPaletteExtractor.fromBitmap(thumbnailUrl, bmp)
            }.getOrNull()
        }
        if (extracted != null) target = extracted
    }

    val p by animateColorAsState(target.primary, AriaMotion.effects(), label = "artPrimary")
    val s by animateColorAsState(target.secondary, AriaMotion.effects(), label = "artSecondary")
    val t by animateColorAsState(target.tertiary, AriaMotion.effects(), label = "artTertiary")
    val deep by animateColorAsState(target.deepBackground, AriaMotion.effects(), label = "artDeep")
    val mid by animateColorAsState(target.midBackground, AriaMotion.effects(), label = "artMid")

    return ArtworkColors(p, s, t, deep, mid, target.isGrayscale)
}
