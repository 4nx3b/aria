package com.aria.music.ui.screens.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aria.music.constants.ReplayPeriod
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveSectionHeader
import com.aria.music.ui.components.M3EConnectedChoiceGroup
import com.aria.music.ui.components.M3EKpiCard
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.components.groupedItemShape
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.LocalExpressiveMotionEnabled
import com.aria.music.ui.viewmodel.StatsUiState
import com.aria.music.ui.viewmodel.StatsViewModel

/** Listening Statistics & swipeable Aria Rewind Story inspired by Mornye. */
@Composable
fun StatsAndRewindScreen(
    statsViewModel: StatsViewModel,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val state by statsViewModel.state.collectAsState()
    var showRewindStory by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text("Listening stats", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                if (state.totalPlays > 0) {
                    Button(
                        onClick = { showRewindStory = true },
                        shape = CircleShape,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rewind")
                    }
                }
            }
        }

        // Period selector (official M3E Connected Button Group)
        item {
            M3EConnectedChoiceGroup(
                options = ReplayPeriod.entries,
                selected = state.period,
                label = { it.label },
                onSelect = { statsViewModel.selectPeriod(it) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        // Expressive KPI Bento Row with organic MaterialShapes corner accents
        item {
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

        // Daily bar chart
        if (state.dailyStats.isNotEmpty()) {
            item {
                val barColor = MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Daily listening", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(14.dp))
                        val recent = state.dailyStats.takeLast(14)
                        val maxMs = (recent.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(1L)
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
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                        ) {
                            val grow = barAnim.value.coerceIn(0f, 1.08f)
                            val gap = 6.dp.toPx()
                            val barW = ((size.width - gap * (recent.size - 1)) / recent.size).coerceAtLeast(6f)
                            recent.forEachIndexed { idx, stat ->
                                val frac = (stat.totalMs.toFloat() / maxMs.toFloat()).coerceIn(0.06f, 1f)
                                val h = (size.height * frac * grow).coerceIn(4f, size.height)
                                val x = idx * (barW + gap)
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - h),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.topTracks.isNotEmpty()) {
            item { ExpressiveSectionHeader(title = "Top songs") }
            itemsIndexed(state.topTracks, key = { _, t -> t.songId }) { idx, track ->
                Surface(
                    shape = groupedItemShape(idx, state.topTracks.size),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                            Text(track.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artistName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Text("${track.playCount} · ${track.totalMs / 60_000L}m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (state.topArtists.isNotEmpty()) {
            item { ExpressiveSectionHeader(title = "Top artists") }
            itemsIndexed(state.topArtists, key = { _, a -> a.artistName }) { idx, artist ->
                Surface(
                    shape = groupedItemShape(idx, state.topArtists.size),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                        Text(artist.artistName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("${artist.totalMs / 60_000L} min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (state.totalPlays == 0) {
            item {
                Text(
                    "Listen to a few tracks and Aria will build your stats and interactive Rewind story automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        }
    }

    if (showRewindStory) {
        RewindStoryDialog(state = state, onDismiss = { showRewindStory = false })
    }
}

@Composable
private fun StatKpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RewindStoryDialog(state: StatsUiState, onDismiss: () -> Unit) {
    val pager = rememberPagerState(pageCount = { 3 })
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val slides = listOf(
            listOf(Color(0xFFFF5C8A), Color(0xFF4A148C)),
            listOf(Color(0xFF2979FF), Color(0xFF00BFA5)),
            listOf(Color(0xFFFF9100), Color(0xFFB71C1C)),
        )
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(slides[page]))
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("ARIA REWIND · ${state.period.label.uppercase()}", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                        when (page) {
                            0 -> {
                                Text("${state.totalListeningMs / 60_000L}", style = MaterialTheme.typography.displayLarge, color = Color.White)
                                Text("minutes of music played across ${state.totalPlays} listens", style = MaterialTheme.typography.titleLarge, color = Color.White.copy(alpha = 0.9f), textAlign = TextAlign.Center)
                            }
                            1 -> {
                                val top = state.topTracks.firstOrNull()
                                if (top != null) {
                                    ArtImage(top.thumbnailUrl, top.title, shape = RoundedCornerShape(28.dp), modifier = Modifier.size(210.dp))
                                    Text("Your #1 song", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
                                    Text(top.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
                                    Text("${top.artistName} · ${top.playCount} plays", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                            2 -> {
                                val topArtist = state.topArtists.firstOrNull()
                                if (topArtist != null) {
                                    ArtImage(topArtist.thumbnailUrl, topArtist.artistName, shape = RoundedCornerShape(percent = 50), modifier = Modifier.size(190.dp))
                                    Text("Most played artist", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
                                    Text(topArtist.artistName, style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
                                    Text("${topArtist.totalMs / 60_000L} minutes together", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }
                }
            }
            // Slide progress dots
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(3) { i ->
                    val dotW by animateDpAsState(
                        targetValue = if (pager.currentPage == i) 24.dp else 8.dp,
                        animationSpec = AriaMotion.spatialFast(),
                        label = "rewindDotW",
                    )
                    Box(
                        modifier = Modifier
                            .size(width = dotW, height = 8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (pager.currentPage == i) 1f else 0.4f)),
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(16.dp),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}
