package com.aria.music.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lightweight, fail-silent Canvas-style looping motion artwork (ArchiveTune #28):
 * smooth GPU-only Ken Burns drift + gentle breathing zoom rendered with zero extra
 * video decoder RAM, strictly gated on playback, reduced motion, Power Saver & RESUMED lifecycle.
 */
@Composable
fun CanvasMotionArtwork(
    url: String?,
    contentDescription: String,
    playing: Boolean,
    shape: RoundedCornerShape,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val motion = LocalExpressiveMotionEnabled.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val powerSave = remember(context) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }
    val animate = enabled && motion && playing && !powerSave && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

    val phaseState = if (animate) {
        rememberInfiniteTransition(label = "canvasMotion").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
            label = "canvasPhase",
        )
    } else null

    Box(modifier = modifier.clip(shape)) {
        ArtImage(
            url = url,
            contentDescription = contentDescription,
            shape = shape,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = phaseState?.value
                    if (p != null) {
                        val s = 1.045f + 0.03f * sin(p)
                        scaleX = s
                        scaleY = s
                        translationX = 10f * cos(p)
                        translationY = 6f * sin(p * 1.5f)
                    } else {
                        scaleX = 1f
                        scaleY = 1f
                    }
                },
        )
    }
}
