package com.aria.music.ui.screens.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.constants.ReplayPeriod
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveSectionHeader
import com.aria.music.ui.components.M3EConnectedChoiceGroup
import com.aria.music.ui.components.M3EKpiCard
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.components.groupedItemShape
import com.aria.music.ui.motion.M3EAnimatedCounter
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import com.aria.music.ui.viewmodel.StatsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Listening Statistics screen with crisp high-contrast Daily Listening chart
 * and the 2026 YouTube Music Recap-style video story ([Rewind2026StoryDialog]).
 */
@Composable
fun StatsAndRewindScreen(
    statsViewModel: StatsViewModel,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val state by statsViewModel.state.collectAsState()
    val haptic = LocalHapticFeedback.current
    var showRewindStory by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "stats_hdr", contentType = "header") {
                val rewindSrc = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        "Listening stats",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.totalPlays > 0) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showRewindStory = true
                            },
                            shape = CircleShape,
                            interactionSource = rewindSrc,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .m3ePressSquish(rewindSrc, pressedScale = 0.92f),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rewind")
                        }
                    }
                }
            }

            // Period selector (official M3E Connected Button Group)
            item(key = "stats_period", contentType = "controls") {
                M3EConnectedChoiceGroup(
                    options = ReplayPeriod.entries,
                    selected = state.period,
                    label = { it.label },
                    onSelect = { statsViewModel.selectPeriod(it) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Expressive KPI Bento Row with high-contrast container-matched labels
            item(key = "stats_kpi", contentType = "kpi") {
                val minutes = state.totalListeningMs / 60_000L
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    M3EKpiCard("Minutes", minutes.toString(), M3EShapes.cookie9, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                    M3EKpiCard("Plays", state.totalPlays.toString(), M3EShapes.softBurst, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
                    M3EKpiCard("Artists", state.uniqueArtists.toString(), M3EShapes.clover4, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, Modifier.weight(1f))
                }
            }

            // High-contrast interactive Daily Listening card with explicit semantic colors & day labels
            if (state.dailyStats.isNotEmpty()) {
                item(key = "stats_daily", contentType = "chart") {
                    val recent = remember(state.dailyStats) { state.dailyStats.takeLast(14) }
                    val maxMs = remember(recent) { (recent.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(1L) }
                    val peakMin = (maxMs / 60_000L).toInt()
                    val avgMin = (recent.map { it.totalMs }.average() / 60_000.0).toInt()
                    var selectedIdx by remember(recent) { mutableIntStateOf(recent.lastIndex.coerceAtLeast(0)) }

                    val barColor = MaterialTheme.colorScheme.primary
                    val dimBarColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)
                    val trackBgColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    val motion = LocalExpressiveMotionEnabled.current
                    val barAnim = remember { Animatable(if (motion) 0f else 1f) }
                    LaunchedEffect(state.period, recent.size, motion) {
                        if (!motion) {
                            barAnim.snapTo(1f)
                        } else {
                            barAnim.snapTo(0f)
                            barAnim.animateTo(1f, AriaMotion.spatialDefault())
                        }
                    }

                    val fmt = remember { SimpleDateFormat("MMM d", Locale.US) }
                    val shortFmt = remember { SimpleDateFormat("d", Locale.US) }
                    val selectedStat = recent.getOrNull(selectedIdx)

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Daily listening",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ) {
                                    Text(
                                        text = "${peakMin}m peak · ${avgMin}m avg",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            if (selectedStat != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = fmt.format(Date(selectedStat.dayKey * 86_400_000L)),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    M3EAnimatedCounter(
                                        value = "${selectedStat.totalMs / 60_000L} min",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                                    .pointerInput(recent.size) {
                                        detectTapGestures { offset ->
                                            if (recent.isNotEmpty() && size.width > 0) {
                                                val idx = ((offset.x / size.width.toFloat()) * recent.size)
                                                    .toInt()
                                                    .coerceIn(0, recent.lastIndex)
                                                if (idx != selectedIdx) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    selectedIdx = idx
                                                }
                                            }
                                        }
                                    },
                            ) {
                                val grow = barAnim.value.coerceIn(0f, 1.08f)
                                val gap = 6.dp.toPx()
                                val barW = ((size.width - gap * (recent.size - 1)) / recent.size).coerceAtLeast(6f)
                                recent.forEachIndexed { idx, stat ->
                                    val x = idx * (barW + gap)
                                    // Subtle full-height track capsule so short days stay visually anchored
                                    drawRoundRect(
                                        color = trackBgColor,
                                        topLeft = Offset(x, 0f),
                                        size = Size(barW, size.height),
                                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                    )
                                    val frac = (stat.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0.08f, 1f)
                                    val h = (size.height * frac * grow).coerceIn(6f, size.height)
                                    drawRoundRect(
                                        color = if (idx == selectedIdx) barColor else dimBarColor,
                                        topLeft = Offset(x, size.height - h),
                                        size = Size(barW, h),
                                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                    )
                                }
                            }

                            // Crisp high-contrast X-axis day numbers (auto-strided to prevent overlap)
                            val stride = if (recent.size > 10) 2 else 1
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                recent.forEachIndexed { idx, stat ->
                                    val show = idx % stride == 0 || idx == recent.lastIndex
                                    Text(
                                        text = if (show) shortFmt.format(Date(stat.dayKey * 86_400_000L)) else "",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = if (idx == selectedIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.topTracks.isNotEmpty()) {
                item(key = "stats_top_tracks_hdr", contentType = "subheader") {
                    ExpressiveSectionHeader(title = "Top songs")
                }
                itemsIndexed(state.topTracks, key = { _, t -> t.songId }, contentType = { _, _ -> "top_track" }) { idx, track ->
                    Surface(
                        shape = groupedItemShape(idx, state.topTracks.size),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${idx + 1}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(28.dp),
                            )
                            ArtImage(track.thumbnailUrl, track.title, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(48.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artistName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                "${track.playCount} · ${track.totalMs / 60_000L}m",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (state.topArtists.isNotEmpty()) {
                item(key = "stats_top_artists_hdr", contentType = "subheader") {
                    ExpressiveSectionHeader(title = "Top artists")
                }
                itemsIndexed(state.topArtists, key = { _, a -> a.artistName }, contentType = { _, _ -> "top_artist" }) { idx, artist ->
                    Surface(
                        shape = groupedItemShape(idx, state.topArtists.size),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { artist.artistId?.let(onOpenArtist) },
                        enabled = artist.artistId != null,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${idx + 1}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.width(28.dp),
                            )
                            ArtImage(artist.thumbnailUrl, artist.artistName, shape = M3EShapes.cookie9, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(artist.artistName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${artist.totalMs / 60_000L} min",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (state.totalPlays == 0) {
                item(key = "stats_empty", contentType = "empty") {
                    Text(
                        "Listen to a few tracks and Aria will build your stats and interactive 2026 Rewind story automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                    )
                }
            }
        }
    }

    if (showRewindStory) {
        Rewind2026StoryDialog(state = state, onDismiss = { showRewindStory = false })
    }
}
