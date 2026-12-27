package com.aria.music.ui.screens.gesture

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aria.music.constants.PlayerGestureAction
import com.aria.music.ui.theme.AriaMotion

/** Dedicated Gesture Customizer with interactive live preview card inspired by Sora (`ui/screens/gesture`). */
@Composable
fun GestureStudioDialog(
    currentDoubleTap: PlayerGestureAction,
    swipeEnabled: Boolean,
    onSelectDoubleTap: (PlayerGestureAction) -> Unit,
    onToggleSwipe: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var pulse by remember { mutableStateOf(false) }
    var lastEvent by remember { mutableStateOf("Double-tap this card to test!") }
    val scale by animateFloatAsState(if (pulse) 0.94f else 1f, AriaMotion.spatialFast(), label = "gestPulse")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gesture Studio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .pointerInput(currentDoubleTap) {
                            detectTapGestures(
                                onDoubleTap = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    pulse = !pulse
                                    lastEvent = "Triggered: ${currentDoubleTap.label}"
                                },
                            )
                        },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                        Text(lastEvent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Text("Artwork double-tap action", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PlayerGestureAction.entries, key = { it.name }) { act ->
                        val selected = act == currentDoubleTap
                        Surface(
                            shape = if (selected) RoundedCornerShape(10.dp) else CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { onSelectDoubleTap(act) },
                        ) {
                            Text(act.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Swipe tracks to Queue / Like", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = swipeEnabled, onCheckedChange = onToggleSwipe)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}
