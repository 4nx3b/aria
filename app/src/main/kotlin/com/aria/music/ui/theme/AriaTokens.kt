package com.aria.music.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aria.music.constants.AriaUiPreset

/**
 * Shared Material 3 Expressive visual scale & motion tokens for Aria.
 * Inspired by Mornye's token architecture, extended with M3E grouped radii
 * and expressive spring presets.
 */
@Immutable
data class AriaTokens(
    val radiusBadge: Dp = 8.dp,
    val radiusThumb: Dp = 10.dp,
    val radiusCover: Dp = 16.dp,
    val radiusHeroCover: Dp = 28.dp,
    val radiusControl: Dp = 18.dp,
    val radiusCard: Dp = 24.dp,
    val radiusGroupedInner: Dp = 6.dp,
    val radiusSheet: Dp = 32.dp,
    val gapXs: Dp = 4.dp,
    val gapSm: Dp = 8.dp,
    val gapMd: Dp = 12.dp,
    val gapLg: Dp = 16.dp,
    val gapXl: Dp = 24.dp,
    val coverMini: Dp = 46.dp,
    val coverCompact: Dp = 48.dp,
    val coverList: Dp = 56.dp,
    val minTouchTarget: Dp = 48.dp,
    val navBarHeight: Dp = 64.dp,
    val miniPlayerHeight: Dp = 64.dp,
    val floatingMarginSide: Dp = 14.dp,
    val floatingMarginBottom: Dp = 10.dp,
    val floatingGap: Dp = 10.dp,
)

val LocalAriaTokens = staticCompositionLocalOf { AriaTokens() }
val LocalAriaUiPreset = staticCompositionLocalOf { AriaUiPreset.MATERIAL_3_EXPRESSIVE }
val LocalExpressiveMotionEnabled = staticCompositionLocalOf { true }
val LocalFloatingBlurEnabled = staticCompositionLocalOf { true }

object AriaMotion {
    /** Fast spatial spring for buttons, chips, toggles, and active indicators. */
    fun <T> spatialFast() = spring<T>(
        dampingRatio = 0.65f,
        stiffness = 700f,
    )

    /** Balanced spatial spring for list reveals, cards, and transport squishing. */
    fun <T> spatialDefault() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 420f,
    )

    /** Expansive spatial spring for full-screen sheets like Now Playing. */
    fun <T> spatialSlow() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = 260f,
    )

    /** Smooth damped effects spring for color, alpha, and elevation transitions. */
    fun <T> effects() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
}
