package com.aria.music.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aria.music.ui.motion.M3EAnimatedCounter
import com.aria.music.ui.theme.AriaMotion

/**
 * Shared Material 3 Expressive component kit built directly on official
 * `androidx.compose.material3:1.5.0-alpha18` expressive APIs.
 *
 * Scoped cleanly so future non-M3E presets can substitute their own primitives
 * without altering Material 3 Expressive components.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object M3EShapes {
    val cookie9: Shape @Composable get() = MaterialShapes.Cookie9Sided.toShape()
    val cookie6: Shape @Composable get() = MaterialShapes.Cookie6Sided.toShape()
    val cookie4: Shape @Composable get() = MaterialShapes.Cookie4Sided.toShape()
    val clover4: Shape @Composable get() = MaterialShapes.Clover4Leaf.toShape()
    val softBurst: Shape @Composable get() = MaterialShapes.SoftBurst.toShape()
    val verySunny: Shape @Composable get() = MaterialShapes.VerySunny.toShape()
    val sunny: Shape @Composable get() = MaterialShapes.Sunny.toShape()
    val flower: Shape @Composable get() = MaterialShapes.Flower.toShape()
    val heart: Shape @Composable get() = MaterialShapes.Heart.toShape()
    val arch: Shape @Composable get() = MaterialShapes.Arch.toShape()
    val pill: Shape @Composable get() = MaterialShapes.Pill.toShape()
    val oval: Shape @Composable get() = MaterialShapes.Oval.toShape()

    /** Deterministic organic shape rotation for mood & genre bento cards. */
    @Composable
    fun decorativeFor(index: Int): Shape = when (index.mod(6)) {
        0 -> softBurst
        1 -> clover4
        2 -> cookie9
        3 -> verySunny
        4 -> flower
        else -> arch
    }
}

/**
 * Official Material 3 Expressive Connected Button Group built with `ToggleButton`
 * and `ButtonGroupDefaults.connected*ButtonShapes()`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> M3EConnectedChoiceGroup(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            ToggleButton(
                checked = isSelected,
                enabled = enabled,
                onCheckedChange = {
                    if (!isSelected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option)
                    }
                },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = ToggleButtonDefaults.toggleButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

data class M3ESplitAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

/**
 * Official Material 3 Expressive `SplitButtonLayout` for primary Play actions
 * paired with an expanding morphing dropdown chevron menu.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3ESplitPlayButton(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    menuActions: List<M3ESplitAction>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val chevronDeg by animateFloatAsState(
        targetValue = if (menuExpanded) 180f else 0f,
        animationSpec = AriaMotion.spatialFast(),
        label = "splitChevron",
    )

    Box(modifier = modifier) {
        SplitButtonLayout(
            leadingButton = {
                SplitButtonDefaults.LeadingButton(
                    onClick = onPrimaryClick,
                    enabled = enabled,
                ) {
                    Icon(
                        imageVector = primaryIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            },
            trailingButton = {
                SplitButtonDefaults.TrailingButton(
                    checked = menuExpanded,
                    onCheckedChange = { menuExpanded = it },
                    enabled = enabled && menuActions.isNotEmpty(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "More play options",
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = chevronDeg },
                    )
                }
            },
        )
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            menuActions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    leadingIcon = { Icon(action.icon, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        action.onClick()
                    },
                )
            }
        }
    }
}

/** Organic Material 3 Expressive icon tile masked with a `MaterialShapes` polygon. */
@Composable
fun M3EBadgeIconTile(
    icon: ImageVector,
    shape: Shape = M3EShapes.cookie4,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Official Material 3 Expressive `LinearWavyProgressIndicator` wrapper with safe bounds. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3EWavyProgressBar(
    progress: () -> Float,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    modifier: Modifier = Modifier,
) {
    LinearWavyProgressIndicator(
        progress = { progress().coerceIn(0f, 1f) },
        color = color,
        trackColor = trackColor,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Bold expressive editorial KPI card featuring oversized numeric typography and organic shape accent. */
@Composable
fun M3EKpiCard(
    label: String,
    value: String,
    accentShape: Shape,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(containerColor)
            .padding(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .align(Alignment.TopEnd)
                .graphicsLayer {
                    translationX = 16f
                    translationY = -16f
                    alpha = 0.16f
                }
                .clip(accentShape)
                .background(accentColor),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            M3EAnimatedCounter(
                value = value,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
