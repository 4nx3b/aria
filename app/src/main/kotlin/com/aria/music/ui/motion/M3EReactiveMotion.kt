package com.aria.music.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aria.music.nativecore.RustCore
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Zero-subcomposition Material 3 Expressive squash-and-stretch press feedback.
 * Defers scale reads strictly to `placeWithLayer` for 120 fps gesture responsiveness.
 */
fun Modifier.m3ePressSquish(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f,
): Modifier = this then M3EPressSquishElement(interactionSource, pressedScale)

private data class M3EPressSquishElement(
    val interactionSource: MutableInteractionSource,
    val pressedScale: Float,
) : ModifierNodeElement<M3EPressSquishNode>() {
    override fun create() = M3EPressSquishNode(interactionSource, pressedScale)
    override fun update(node: M3EPressSquishNode) {
        val changed = node.interactionSource !== interactionSource
        node.interactionSource = interactionSource
        node.pressedScale = pressedScale
        if (changed) node.restartObserver()
    }
}

private class M3EPressSquishNode(
    var interactionSource: MutableInteractionSource,
    var pressedScale: Float,
) : LayoutModifierNode, CompositionLocalConsumerModifierNode, Modifier.Node() {
    private val scaleXAnim = Animatable(1f)
    private val scaleYAnim = Animatable(1f)
    private var observerJob: Job? = null

    override fun onAttach() {
        restartObserver()
    }

    fun restartObserver() {
        observerJob?.cancel()
        if (!isAttached) return
        val enabled = currentValueOf(LocalExpressiveMotionEnabled)
        if (!enabled) return
        observerJob = coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        launch { scaleXAnim.animateTo(pressedScale * 1.02f, AriaMotion.spatialFast()) }
                        launch { scaleYAnim.animateTo(pressedScale, AriaMotion.spatialFast()) }
                    }
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        launch { scaleXAnim.animateTo(1f, AriaMotion.spatialFast()) }
                        launch { scaleYAnim.animateTo(1f, AriaMotion.spatialFast()) }
                    }
                }
            }
        }
    }

    override fun onDetach() {
        observerJob?.cancel()
        observerJob = null
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scaleXAnim.value
                scaleY = scaleYAnim.value
            }
        }
    }
}

/**
 * Returns a smoothed, non-delegated live audio RMS `State<Float>` polled at ~25 fps
 * strictly while playing, motion is enabled, battery saver is off, and lifecycle is `RESUMED`.
 * Read `.value` strictly inside `graphicsLayer` or `drawBehind` to avoid recomposition.
 */
@Composable
fun rememberLiveRustRms(active: Boolean): State<Float> {
    val animate = rememberShouldAnimateFx(active = active)
    val state = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) {
            state.floatValue = 0f
            return@LaunchedEffect
        }
        var phase = 0f
        while (true) {
            val sample = if (RustCore.isAvailable) {
                RustCore.getRms().coerceIn(0f, 1f)
            } else {
                phase += 0.28f
                (0.22f + 0.14f * sin(phase)).coerceIn(0f, 1f)
            }
            val cur = state.floatValue
            state.floatValue = if (sample > cur) sample else cur * 0.78f + sample * 0.22f
            delay(40L)
        }
    }
    return state
}

/**
 * Live 4-band audio-reactive equalizer strip driven directly by Aria's Rust FFT spectrum.
 * Draws purely in the Draw phase so lists & mini player never recompose on audio frames.
 */
@Composable
fun M3EAudioReactiveBars(
    playing: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    barCount: Int = 4,
    width: Dp = 18.dp,
    height: Dp = 15.dp,
) {
    val animate = rememberShouldAnimateFx(active = playing)
    val levels = remember(barCount) { FloatArray(barCount) { 0.28f } }
    val fftScratch = remember { FloatArray(16) }
    val tick = remember { mutableIntStateOf(0) }

    LaunchedEffect(animate, barCount) {
        if (!animate) {
            for (i in 0 until barCount) levels[i] = 0.26f + (i % 2) * 0.18f
            tick.intValue++
            return@LaunchedEffect
        }
        var phase = 0f
        while (true) {
            val gotRust = RustCore.isAvailable && RustCore.computeSpectrum(fftScratch)
            if (gotRust) {
                val binsPerBar = (16 / barCount).coerceAtLeast(1)
                for (b in 0 until barCount) {
                    var sum = 0f
                    val start = b * binsPerBar
                    for (k in 0 until binsPerBar) sum += fftScratch[(start + k).coerceAtMost(15)]
                    val target = ((sum / binsPerBar) * 1.35f).coerceIn(0.18f, 1f)
                    levels[b] = if (target > levels[b]) target else levels[b] * 0.72f + target * 0.28f
                }
            } else {
                phase += 0.36f
                for (b in 0 until barCount) {
                    val target = (0.50f + 0.36f * sin(phase + b * 1.25f)).coerceIn(0.20f, 0.96f)
                    levels[b] = levels[b] * 0.65f + target * 0.35f
                }
            }
            tick.intValue++
            delay(40L)
        }
    }

    Canvas(modifier = modifier.size(width = width, height = height)) {
        @Suppress("UNUSED_EXPRESSION")
        tick.intValue
        val gap = 2.dp.toPx()
        val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
        for (i in 0 until barCount) {
            val frac = levels[i].coerceIn(0.18f, 1f)
            val h = size.height * frac
            val x = i * (barW + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, (size.height - h) / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

/**
 * Organic `MaterialShapes` polygon backdrop that gently rotates and breathes with real Rust RMS
 * energy while playing — phase-deferred purely to `graphicsLayer`.
 */
@Composable
fun M3EAudioReactivePolygonHalo(
    shape: Shape,
    color: Color,
    playing: Boolean,
    modifier: Modifier = Modifier,
    baseScale: Float = 1.0f,
    pulseStrength: Float = 0.14f,
    rotationPeriodMs: Int = 22_000,
) {
    val animate = rememberShouldAnimateFx(active = playing)
    val rms = rememberLiveRustRms(active = playing)
    val angle = if (animate) {
        rememberInfiniteTransition(label = "polyHaloRot").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(rotationPeriodMs, easing = LinearEasing)),
            label = "polyHaloDeg",
        )
    } else null

    Box(
        modifier = modifier
            .graphicsLayer {
                val boost = (rms.value * 1.8f).coerceIn(0f, 1f) * pulseStrength
                val s = baseScale + boost
                scaleX = s
                scaleY = s
                rotationZ = angle?.value ?: 0f
                alpha = if (playing) (0.20f + boost * 0.85f).coerceIn(0f, 0.42f) else 0.12f
            }
            .clip(shape)
            .background(color),
    )
}

/**
 * Soft concentric tonal ripple waves radiating behind focal transport buttons on live Rust RMS peaks.
 */
@Composable
fun M3EReactivePlaybackRipple(
    playing: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val animate = rememberShouldAnimateFx(active = playing)
    val rms = rememberLiveRustRms(active = playing)
    val ringPhase = if (animate) {
        rememberInfiniteTransition(label = "playRipple").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_800, easing = LinearEasing)),
            label = "playRippleT",
        )
    } else null

    Box(
        modifier = modifier.drawBehind {
            if (!animate) return@drawBehind
            val t = ringPhase?.value ?: 0f
            val energy = (rms.value * 1.7f).coerceIn(0.15f, 1f)
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = size.minDimension * 0.42f
            for (i in 0 until 2) {
                val p = (t + i * 0.5f) % 1f
                val rad = baseR * (1.0f + p * (0.45f + energy * 0.35f))
                val a = (1f - p) * (0.16f + energy * 0.16f)
                drawCircle(
                    color = color.copy(alpha = a),
                    radius = rad,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        },
    )
}

/**
 * Reusable interactive M3E filter/sort/tab chip with corner morph, selection spring pop,
 * squash-and-stretch press feedback, and subtle haptic detent.
 */
@Composable
fun M3EInteractiveMorphChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    unselectedContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val haptic = LocalHapticFeedback.current
    val src = remember { MutableInteractionSource() }
    val pop = remember { Animatable(1f) }
    val motion = LocalExpressiveMotionEnabled.current

    LaunchedEffect(selected) {
        if (selected && motion) {
            pop.snapTo(0.92f)
            pop.animateTo(1f, AriaMotion.spatialFast())
        }
    }

    val corner by animateDpAsState(
        targetValue = if (selected) 12.dp else 22.dp,
        animationSpec = AriaMotion.spatialFast(),
        label = "morphChipCorner",
    )
    val bg by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else unselectedContainerColor,
        animationSpec = AriaMotion.effects(),
        label = "morphChipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) selectedContentColor else unselectedContentColor,
        animationSpec = AriaMotion.effects(),
        label = "morphChipFg",
    )

    Surface(
        shape = RoundedCornerShape(corner),
        color = bg,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = src,
        modifier = modifier
            .m3ePressSquish(src, pressedScale = 0.92f)
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
        )
    }
}

/**
 * Interactive Like heart with tactile spring pop, playful tilt wiggle, expanding radial ring,
 * 8-particle spark burst, and haptic feedback.
 */
@Composable
fun M3ELikedHeartBurst(
    liked: Boolean,
    accentColor: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    idleTint: Color = Color.White.copy(alpha = 0.80f),
    iconSize: Dp = 28.dp,
) {
    val haptic = LocalHapticFeedback.current
    val motion = LocalExpressiveMotionEnabled.current
    val burstTrigger = remember { mutableIntStateOf(0) }
    val ring = remember { Animatable(1f) }
    val tilt = remember { Animatable(0f) }
    val src = remember { MutableInteractionSource() }

    LaunchedEffect(burstTrigger.intValue) {
        if (burstTrigger.intValue > 0 && motion) {
            ring.snapTo(0f)
            tilt.snapTo(-14f)
            launch { ring.animateTo(1f, tween(460)) }
            launch {
                tilt.animateTo(10f, tween(90))
                tilt.animateTo(0f, AriaMotion.spatialFast())
            }
        }
    }

    Box(
        modifier = modifier.size(52.dp),
        contentAlignment = Alignment.Center,
    ) {
        AriaSparkBurst(
            trigger = burstTrigger.intValue,
            color = accentColor,
            modifier = Modifier.size(68.dp),
        )
        Canvas(modifier = Modifier.size(52.dp)) {
            val p = ring.value
            if (p >= 0.99f) return@Canvas
            drawCircle(
                color = accentColor.copy(alpha = (1f - p) * 0.65f),
                radius = size.minDimension * (0.28f + 0.38f * p),
                style = Stroke(width = 2.5.dp.toPx() * (1f - p * 0.6f)),
            )
        }
        IconButton(
            onClick = {
                haptic.performHapticFeedback(if (!liked) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                if (!liked) burstTrigger.intValue++
                onToggle()
            },
            interactionSource = src,
            modifier = Modifier.size(48.dp).m3ePressSquish(src, pressedScale = 0.84f),
        ) {
            AnimatedContent(
                targetState = liked,
                transitionSpec = {
                    (fadeIn(tween(120)) + scaleIn(initialScale = 0.55f, animationSpec = AriaMotion.spatialFast())) togetherWith
                        (fadeOut(tween(90)) + scaleOut(targetScale = 0.55f))
                },
                label = "m3eHeartSwap",
            ) { isLiked ->
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Remove like" else "Like song",
                    tint = if (isLiked) accentColor else idleTint,
                    modifier = Modifier
                        .size(iconSize)
                        .graphicsLayer { rotationZ = tilt.value },
                )
            }
        }
    }
}

/** Smooth spring-rolling numeric readout with tabular numerals (`tnum`). */
@Composable
fun M3EAnimatedCounter(
    value: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            (slideInVertically(AriaMotion.spatialFast()) { it / 2 } + fadeIn(tween(150))) togetherWith
                (slideOutVertically(AriaMotion.spatialFast()) { -it / 2 } + fadeOut(tween(110)))
        },
        modifier = modifier,
        label = "m3eCounter",
    ) { shown ->
        Text(
            text = shown,
            style = style.copy(fontFeatureSettings = "tnum"),
            color = color,
            fontWeight = fontWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Calm vertical breathing float for hero emblems, empty states, and onboarding badges. */
@Composable
fun Modifier.m3eFloatIdle(
    amplitudeDp: Float = 4f,
    periodMs: Int = 3_600,
    active: Boolean = true,
): Modifier {
    val animate = rememberShouldAnimateFx(active = active)
    val offset = if (animate) {
        rememberInfiniteTransition(label = "floatIdle").animateFloat(
            initialValue = -amplitudeDp,
            targetValue = amplitudeDp,
            animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Reverse),
            label = "floatY",
        )
    } else null
    return this.graphicsLayer {
        translationY = (offset?.value ?: 0f) * density
    }
}
