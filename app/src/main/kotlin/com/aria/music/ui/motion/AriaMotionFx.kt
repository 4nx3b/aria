package com.aria.music.ui.motion

import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.aria.music.nativecore.RustCore
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.ArtworkColors
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Shared helper determining whether continuous ambient effects should animate right now. */
@Composable
fun rememberShouldAnimateFx(active: Boolean = true): Boolean {
    val context = LocalContext.current
    val motion = LocalExpressiveMotionEnabled.current
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }
    return active && motion && !powerSave && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
}

/**
 * Staggered kinetic entrance animation implemented as a zero-subcomposition `Modifier.Node`.
 * Caps stagger delay tightly so long feeds never feel sluggish.
 */
fun Modifier.ariaEntrance(index: Int): Modifier = this then AriaEntranceElement(index)

private data class AriaEntranceElement(val index: Int) : ModifierNodeElement<AriaEntranceNode>() {
    override fun create() = AriaEntranceNode(index)
    override fun update(node: AriaEntranceNode) {
        node.index = index
    }
}

private class AriaEntranceNode(var index: Int) :
    LayoutModifierNode,
    CompositionLocalConsumerModifierNode,
    Modifier.Node() {
    private val alpha = Animatable(0f)
    private val offsetY = Animatable(24f)
    private val scale = Animatable(0.96f)
    private var animateEnabled = true

    override fun onAttach() {
        animateEnabled = currentValueOf(LocalExpressiveMotionEnabled)
        if (!animateEnabled) return
        val delayMs = (index.coerceAtMost(8) * 32L)
        coroutineScope.launch {
            alpha.snapTo(0f)
            offsetY.snapTo(24f)
            scale.snapTo(0.96f)
            if (delayMs > 0L) delay(delayMs)
            launch { alpha.animateTo(1f, tween(240)) }
            launch { offsetY.animateTo(0f, AriaMotion.spatialDefault()) }
            launch { scale.animateTo(1f, AriaMotion.spatialFast()) }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                if (!animateEnabled) return@placeWithLayer
                this.alpha = this@AriaEntranceNode.alpha.value
                translationY = this@AriaEntranceNode.offsetY.value
                scaleX = this@AriaEntranceNode.scale.value
                scaleY = this@AriaEntranceNode.scale.value
            }
        }
    }
}

/** Subtle ambient breathing halo behind focal buttons/headers/artwork. */
@Composable
fun AriaAmbientHeaderAura(
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 190.dp,
) {
    val animate = rememberShouldAnimateFx(active = true)
    val phaseState = if (animate) {
        rememberInfiniteTransition(label = "hdrAura").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(9_500, easing = LinearEasing)),
            label = "hdrAuraPhase",
        )
    } else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                val p = phaseState?.value ?: 0.5f
                val cx1 = size.width * (0.24f + 0.14f * cos(p))
                val cy1 = size.height * (0.18f + 0.10f * sin(p))
                val cx2 = size.width * (0.78f + 0.12f * sin(p * 0.8f))
                val cy2 = size.height * (0.24f + 0.12f * cos(p * 0.8f))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(cx1, cy1),
                        radius = size.width * 0.58f,
                    ),
                    center = Offset(cx1, cy1),
                    radius = size.width * 0.58f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryColor.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(cx2, cy2),
                        radius = size.width * 0.52f,
                    ),
                    center = Offset(cx2, cy2),
                    radius = size.width * 0.52f,
                )
            },
    )
}

/**
 * Live audio-reactive luminous aura ring powered directly by Aria's Rust DSP RMS output.
 * Draws purely in the Draw phase so Now Playing never recomposes on audio energy ticks.
 */
@Composable
fun AriaAudioAuraRing(
    playing: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
) {
    val animate = rememberShouldAnimateFx(active = playing)
    val rms = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animate) {
        if (!animate) {
            rms.floatValue = 0f
            return@LaunchedEffect
        }
        while (true) {
            val sample = if (RustCore.isAvailable) RustCore.getRms().coerceIn(0f, 1f) else 0.18f
            val cur = rms.floatValue
            rms.floatValue = if (sample > cur) sample else cur * 0.82f + sample * 0.18f
            delay(40L) // ~25 fps calm reactive bloom
        }
    }

    val spin = if (animate) {
        rememberInfiniteTransition(label = "auraSpin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing)),
            label = "auraDeg",
        )
    } else null

    Canvas(modifier = modifier.fillMaxSize()) {
        val energy = (rms.floatValue * 1.65f).coerceIn(0.08f, 1f)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = size.minDimension * 0.44f
        val outerR = baseR * (1.16f + energy * 0.22f)
        val angleRad = ((spin?.value ?: 0f) * PI / 180.0).toFloat()
        val offX = cos(angleRad) * baseR * 0.16f
        val offY = sin(angleRad) * baseR * 0.16f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.20f + energy * 0.28f),
                    secondaryColor.copy(alpha = 0.08f + energy * 0.14f),
                    Color.Transparent,
                ),
                center = Offset(cx + offX, cy + offY),
                radius = outerR,
            ),
            center = Offset(cx + offX, cy + offY),
            radius = outerR,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryColor.copy(alpha = 0.12f + energy * 0.18f),
                    Color.Transparent,
                ),
                center = Offset(cx - offX, cy - offY),
                radius = outerR * 0.90f,
            ),
            center = Offset(cx - offX, cy - offY),
            radius = outerR * 0.90f,
        )
    }
}

/** Moving specular light sheen border drawn around Aria's floating chrome surfaces. */
@Composable
fun AriaSheenBorder(
    accentColor: Color,
    cornerRadius: Dp,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val animate = rememberShouldAnimateFx(active = active)
    val tState = if (animate) {
        rememberInfiniteTransition(label = "sheen").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4_800, easing = LinearEasing)),
            label = "sheenT",
        )
    } else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val r = cornerRadius.toPx()
                val cr = CornerRadius(r, r)
                val stroke = Stroke(width = 1.25.dp.toPx())
                onDrawBehind {
                    val t = tState?.value ?: 0.3f
                    val startX = -size.width * 0.4f + size.width * 1.8f * t
                    val brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.06f),
                            accentColor.copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0.06f),
                        ),
                        start = Offset(startX - 180f, 0f),
                        end = Offset(startX + 180f, size.height),
                    )
                    drawRoundRect(brush = brush, cornerRadius = cr, style = stroke)
                }
            },
    )
}

/** Radial spark burst fired on Like / Double-Tap gestures (phase-deferred, zero layout thrash). */
@Composable
fun AriaSparkBurst(
    trigger: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val motion = LocalExpressiveMotionEnabled.current
    val progress = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0 && motion) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(520))
        }
    }
    Canvas(modifier = modifier.size(120.dp)) {
        val p = progress.value
        if (p >= 0.99f) return@Canvas
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension * 0.48f
        val alpha = (1f - p).coerceIn(0f, 1f)
        for (i in 0 until 8) {
            val angle = (i * (PI / 4.0) + p * 0.25).toFloat()
            val r = maxR * (0.28f + 0.72f * p)
            val rad = (4.5.dp.toPx() * (1f - p * 0.65f)).coerceAtLeast(1f)
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = rad,
                center = Offset(cx + cos(angle) * r, cy + sin(angle) * r),
            )
        }
    }
}

/** Smooth vertical rolling counter/label swap for numeric readouts, counts, and status badges. */
@Composable
fun AriaRollingText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(AriaMotion.spatialFast()) { it / 2 } + fadeIn(tween(160))) togetherWith
                (slideOutVertically(AriaMotion.spatialFast()) { -it / 2 } + fadeOut(tween(120)))
        },
        modifier = modifier,
        label = "rollingText",
    ) { value ->
        androidx.compose.material3.Text(
            text = value,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = 1,
            overflow = overflow,
        )
    }
}

/** Pulsing luminous halo dot for live audio meters, clip indicators, and active states. */
@Composable
fun AriaPulseDot(
    color: Color,
    active: Boolean,
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp,
) {
    val animate = rememberShouldAnimateFx(active = active)
    val pulseState = if (animate) {
        rememberInfiniteTransition(label = "pulseDot").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_100, easing = LinearEasing)),
            label = "pulseDotT",
        )
    } else null

    Canvas(modifier = modifier.size(dotSize * 2.4f)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = dotSize.toPx() / 2f
        val t = pulseState?.value ?: 0f
        if (active) {
            val haloR = baseR * (1.2f + t * 1.25f)
            drawCircle(
                color = color.copy(alpha = (1f - t) * 0.55f),
                radius = haloR,
                center = Offset(cx, cy),
            )
        }
        drawCircle(
            color = if (active) color else color.copy(alpha = 0.28f),
            radius = baseR,
            center = Offset(cx, cy),
        )
    }
}

private const val LIQUID_RIBBON_AGSL = """
uniform float2 uSize;
uniform float uTime;
layout(color) uniform half4 uColorA;
layout(color) uniform half4 uColorB;
layout(color) uniform half4 uColorBg;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / uSize;
    float w1 = sin(uv.x * 4.2 + uTime * 0.55) * 0.14 + 0.34;
    float w2 = cos(uv.x * 3.1 - uTime * 0.42 + uv.y * 1.4) * 0.18 + 0.62;
    float band1 = smoothstep(0.32, 0.0, abs(uv.y - w1));
    float band2 = smoothstep(0.38, 0.0, abs(uv.y - w2));
    half4 col = mix(uColorBg, uColorA, half(band1 * 0.42));
    col = mix(col, uColorB, half(band2 * 0.34));
    float vig = 1.0 - smoothstep(0.35, 1.05, length(uv - float2(0.5, 0.45)));
    return mix(half4(0.03, 0.03, 0.05, 1.0), col, half(0.45 + 0.55 * vig));
}
"""

/**
 * Original Aria silky animated ribbon backdrop:
 * Single-pass AGSL RuntimeShader on API 33+; reusable `Path.rewind()` flowing ribbons on API 24–32.
 */
@Composable
fun AriaLiquidRibbonBackdrop(
    colors: ArtworkColors,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val animate = rememberShouldAnimateFx(active = playing)
    val timeState = if (animate) {
        rememberInfiniteTransition(label = "ribbonT").animateFloat(
            initialValue = 0f,
            targetValue = (20.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(42_000, easing = LinearEasing)),
            label = "ribbonTime",
        )
    } else null

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(LIQUID_RIBBON_AGSL) }
        val brush = remember(shader) { ShaderBrush(shader) }
        Box(
            modifier = modifier
                .fillMaxSize()
                .drawWithCache {
                    shader.setFloatUniform("uSize", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                    shader.setColorUniform("uColorA", colors.primary.toArgb())
                    shader.setColorUniform("uColorB", colors.tertiary.toArgb())
                    shader.setColorUniform("uColorBg", colors.deepBackground.toArgb())
                    onDrawBehind {
                        shader.setFloatUniform("uTime", timeState?.value ?: 1.2f)
                        drawRect(brush)
                    }
                },
        )
    } else {
        val path = remember { Path() }
        Canvas(modifier = modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(listOf(colors.midBackground, colors.deepBackground, Color(0xFF060609))),
            )
            val t = timeState?.value ?: 0.8f
            val ribbons = listOf(colors.primary to 0.36f, colors.tertiary to 0.62f)
            ribbons.forEachIndexed { idx, (c, yFrac) ->
                path.rewind()
                val step = 28.dp.toPx()
                var x = 0f
                val baseY = size.height * yFrac
                while (x <= size.width + step) {
                    val y = baseY + sin(x / 180f + t * (0.4f + idx * 0.2f)) * 56.dp.toPx()
                    if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                    x += step
                }
                drawPath(
                    path = path,
                    color = c.copy(alpha = 0.20f),
                    style = Stroke(width = 72.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}
