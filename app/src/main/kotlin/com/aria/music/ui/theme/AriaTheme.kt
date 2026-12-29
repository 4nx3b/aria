package com.aria.music.ui.theme

import android.os.Build
import androidx.annotation.FontRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aria.music.R
import com.aria.music.constants.AppFont
import com.aria.music.constants.ThemeMode
import com.aria.music.models.AriaSettings
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme

@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(@FontRes resId: Int, roundness: Float? = null): FontFamily {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        return FontFamily(Font(resId))
    }
    fun variant(weight: FontWeight): Font {
        val settings = if (roundness != null) {
            FontVariation.Settings(
                weight,
                androidx.compose.ui.text.font.FontStyle.Normal,
                FontVariation.Setting("ROND", roundness),
            )
        } else {
            FontVariation.Settings(weight, androidx.compose.ui.text.font.FontStyle.Normal)
        }
        return Font(resId = resId, weight = weight, variationSettings = settings)
    }
    return FontFamily(
        variant(FontWeight.Normal),
        variant(FontWeight.Medium),
        variant(FontWeight.SemiBold),
        variant(FontWeight.Bold),
        variant(FontWeight.ExtraBold),
    )
}

private fun resolveFontPair(appFont: AppFont): Pair<FontFamily, FontFamily> = when (appFont) {
    AppFont.GOOGLE_SANS_FLEX ->
        variableFontFamily(R.font.google_sans_flex, roundness = 100f) to
            variableFontFamily(R.font.google_sans_flex, roundness = 45f)
    AppFont.INTER ->
        variableFontFamily(R.font.inter_variable).let { it to it }
    AppFont.LEXEND ->
        variableFontFamily(R.font.lexend_variable).let { it to it }
    AppFont.SYSTEM ->
        FontFamily.SansSerif to FontFamily.SansSerif
}

private fun buildAriaTypography(appFont: AppFont): Typography {
    val (display, body) = resolveFontPair(appFont)
    return Typography(
        displayLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 52.sp,
            lineHeight = 56.sp,
            letterSpacing = (-1.6).sp,
        ),
        displayMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 38.sp,
            lineHeight = 42.sp,
            letterSpacing = (-1.1).sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 32.sp,
            lineHeight = 36.sp,
            letterSpacing = (-0.8).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            lineHeight = 31.sp,
            letterSpacing = (-0.55).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.3).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.2).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            letterSpacing = (-0.1).sp,
        ),
        titleSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            letterSpacing = 0.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 23.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.05.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
            fontFeatureSettings = "tnum",
        ),
        labelSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.35.sp,
            fontFeatureSettings = "tnum",
        ),
    )
}

private val AriaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

private fun ColorScheme.applyAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0D),
    surfaceContainer = Color(0xFF121216),
    surfaceContainerHigh = Color(0xFF1A1A20),
    surfaceContainerHighest = Color(0xFF23232B),
)

private fun ColorScheme.applySofterLight(): ColorScheme = copy(
    surface = lerp(surface, onSurface, 0.045f),
    background = lerp(background, onSurface, 0.045f),
    surfaceContainerLow = lerp(surfaceContainerLow, onSurface, 0.035f),
    surfaceContainer = lerp(surfaceContainer, onSurface, 0.03f),
)

@Composable
fun AriaTheme(
    settings: AriaSettings,
    content: @Composable () -> Unit,
) {
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val baseScheme = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        rememberDynamicColorScheme(
            seedColor = Color(settings.seedColorArgb),
            isDark = isDark,
            style = PaletteStyle.Expressive,
        )
    }
    val finalScheme = when {
        isDark && settings.amoledDark -> baseScheme.applyAmoled()
        !isDark && settings.softerLight -> baseScheme.applySofterLight()
        else -> baseScheme
    }
    val preset = settings.uiPreset
    val effectiveFont = preset.lockedFont ?: settings.appFont
    val effectiveMotion = preset.lockedExpressiveMotion ?: settings.expressiveMotion
    val typography = remember(effectiveFont) { buildAriaTypography(effectiveFont) }

    CompositionLocalProvider(
        LocalAriaTokens provides AriaTokens(),
        LocalAriaUiPreset provides preset,
        LocalExpressiveMotionEnabled provides effectiveMotion,
        LocalFloatingBlurEnabled provides settings.floatingBlur,
    ) {
        MaterialExpressiveTheme(
            colorScheme = finalScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = AriaShapes,
            typography = typography,
            content = content,
        )
    }
}
