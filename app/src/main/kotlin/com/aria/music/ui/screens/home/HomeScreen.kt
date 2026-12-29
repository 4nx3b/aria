package com.aria.music.ui.screens.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalCenteredHeroCarousel
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.data.db.PinnedItemEntity
import com.aria.music.data.recommendation.SmartMix
import com.aria.music.extensions.highResThumbnail
import com.aria.music.extensions.toAriaMetadata
import com.aria.music.models.AccountProfile
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.AriaBrandEmblem
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveSectionHeader
import com.aria.music.ui.components.M3EBadgeIconTile
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.components.ShimmerHomeSkeleton
import com.aria.music.ui.components.expressivePressScale
import com.aria.music.ui.components.groupedItemShape
import com.aria.music.ui.motion.AriaAmbientHeaderAura
import com.aria.music.ui.motion.ariaEntrance
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.viewmodel.HomeViewModel
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import java.util.Calendar

@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel,
    account: AccountProfile,
    pinnedItems: List<PinnedItemEntity>,
    recentlyPlayed: List<MediaMetadata>,
    smartMixes: List<SmartMix> = emptyList(),
    bottomPadding: PaddingValues,
    onPlayTrack: (MediaMetadata) -> Unit,
    onPlayMix: (List<MediaMetadata>) -> Unit = { tracks -> tracks.firstOrNull()?.let(onPlayTrack) },
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSignIn: () -> Unit,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    val state by homeViewModel.state.collectAsState()
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late night"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AriaAmbientHeaderAura(
            primaryColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.tertiary,
            height = 240.dp,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { homeViewModel.loadHome(chip = state.selectedChip, isRefresh = true) },
            modifier = Modifier.fillMaxSize(),
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Expressive Greeting Header
            item(key = "header", contentType = "header") {
                Row(
                    modifier = Modifier
                        .ariaEntrance(0)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (account.signedIn && account.name.isNotBlank()) {
                                "$greeting, ${account.name.substringBefore(' ')}"
                            } else greeting,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AriaBrandEmblem(modifier = Modifier.size(32.dp), breathing = true)
                            Text(
                                text = "Aria",
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    IconButton(onClick = onOpenStats) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = "Listening Stats")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(M3EShapes.cookie9)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(onClick = { if (account.signedIn) onOpenSettings() else onOpenSignIn() }),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (account.signedIn && account.photoUrl.isNotBlank()) {
                            ArtImage(
                                url = account.photoUrl,
                                contentDescription = account.name,
                                shape = M3EShapes.cookie9,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = "Account",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            // Sign-in prompt chip if guest
            if (!account.signedIn) {
                item(key = "guest_banner", contentType = "banner") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        onClick = onOpenSignIn,
                        modifier = Modifier
                            .ariaEntrance(1)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            M3EBadgeIconTile(
                                icon = Icons.Rounded.Person,
                                shape = M3EShapes.verySunny,
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                size = 44.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Sign in to YouTube Music",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    "Sync likes, playlists, and personalized picks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    "Sign in",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Mood/genre filter chips from YouTube Music
            if (state.chips.isNotEmpty()) {
                item(key = "chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            val selected = state.selectedChip == null
                            MoodChipPill(
                                label = "For you",
                                selected = selected,
                                onClick = { homeViewModel.loadHome(null) },
                            )
                        }
                        itemsIndexed(state.chips, key = { idx, chip -> "chip_${idx}_${chip.title}" }) { _, chip ->
                            MoodChipPill(
                                label = chip.title,
                                selected = state.selectedChip?.title == chip.title,
                                onClick = { homeViewModel.loadHome(chip) },
                            )
                        }
                    }
                }
            }

            // Pinned shortcuts (Mornye-inspired feature)
            if (pinnedItems.isNotEmpty()) {
                item(key = "pinned_header") {
                    ExpressiveSectionHeader(title = "Pinned")
                }
                item(key = "pinned_grid") {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pinnedItems.take(6).chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { pin ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        onClick = {
                                            when (pin.type) {
                                                "album" -> onOpenAlbum(pin.id)
                                                "artist" -> onOpenArtist(pin.id)
                                                "playlist" -> onOpenPlaylist(pin.id)
                                                else -> onPlayTrack(
                                                    MediaMetadata(
                                                        id = pin.id,
                                                        title = pin.title,
                                                        artists = listOf(MediaMetadata.Artist(null, pin.subtitle)),
                                                        thumbnailUrl = pin.thumbnailUrl,
                                                    ),
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(58.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(end = 10.dp),
                                        ) {
                                            ArtImage(
                                                url = pin.thumbnailUrl,
                                                contentDescription = pin.title,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier.size(58.dp),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    pin.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    pin.subtitle.ifBlank { pin.type.replaceFirstChar(Char::uppercase) },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Icon(
                                                Icons.Rounded.PushPin,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // On-Device Smart Mixes in official M3E Centered Hero Carousel
            if (smartMixes.isNotEmpty()) {
                item(key = "smart_mixes", contentType = "hero_carousel") {
                    Column(modifier = Modifier.ariaEntrance(2), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveSectionHeader(title = "Made for you")
                        HomeHeroCarousel(smartMixes = smartMixes, onPlayMix = onPlayMix)
                    }
                }
            }

            // Continue Listening in official M3E Multi-Browse Carousel
            if (recentlyPlayed.isNotEmpty()) {
                item(key = "recent", contentType = "multi_carousel") {
                    Column(modifier = Modifier.ariaEntrance(3), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveSectionHeader(title = "Jump back in")
                        HomeRecentCarousel(tracks = recentlyPlayed.take(14), onPlayTrack = onPlayTrack)
                    }
                }
            }

            // Expressive Taste Bento Cards with organic MaterialShapes watermark silhouettes
            if (recentlyPlayed.size >= 3) {
                item(key = "taste_shortcuts", contentType = "bento") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveSectionHeader(title = "Made for your ears", subtitle = "Built locally from your listening")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                onClick = { onPlayTrack(recentlyPlayed.first()) },
                                modifier = Modifier.weight(1f).height(98.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .size(84.dp)
                                            .align(Alignment.BottomEnd)
                                            .graphicsLayer {
                                                translationX = 22f
                                                translationY = 22f
                                                alpha = 0.22f
                                            }
                                            .clip(M3EShapes.softBurst)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(16.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("On Repeat", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text("${recentlyPlayed.size} tracks ready", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f))
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                onClick = { onOpenStats() },
                                modifier = Modifier.weight(1f).height(98.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .size(80.dp)
                                            .align(Alignment.BottomEnd)
                                            .graphicsLayer {
                                                translationX = 20f
                                                translationY = 20f
                                                alpha = 0.22f
                                            }
                                            .clip(M3EShapes.clover4)
                                            .background(MaterialTheme.colorScheme.tertiary),
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(16.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("Aria Rewind", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                        Text("See your top stats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.80f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Loading / Error states
            if (state.loading) {
                item(key = "loading") {
                    ShimmerHomeSkeleton(modifier = Modifier.padding(top = 8.dp))
                }
            } else if (state.error != null && state.sections.isEmpty()) {
                item(key = "error") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                "Couldn't load YouTube Music",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                state.error.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(onClick = { homeViewModel.loadHome(chip = state.selectedChip) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Try again")
                            }
                        }
                    }
                }
            }

            // YouTube Music Home Shelves
            itemsIndexed(
                state.sections,
                key = { secIdx, sec -> "sec_${secIdx}_${sec.title}_${sec.items.firstOrNull()?.id}" },
                contentType = { _, _ -> "shelf" },
            ) { secIdx, section ->
                Column(modifier = Modifier.ariaEntrance(secIdx.coerceAtMost(6) + 2), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpressiveSectionHeader(title = section.title)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(
                            section.items,
                            key = { itemIdx, item -> "item_${secIdx}_${itemIdx}_${item.id}" },
                        ) { _, item ->
                            YTItemShelfCard(
                                item = item,
                                onPlayTrack = onPlayTrack,
                                onOpenAlbum = onOpenAlbum,
                                onOpenArtist = onOpenArtist,
                                onOpenPlaylist = onOpenPlaylist,
                            )
                        }
                    }
                }
            }

            // Load more pagination button
            if (state.continuation != null && !state.loading) {
                item(key = "load_more") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = { homeViewModel.loadMore() },
                        ) {
                            Text(
                                "Load more picks",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MoodChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = AriaMotion.effects(),
        label = "chipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = AriaMotion.effects(),
        label = "chipFg",
    )
    val corner by animateDpAsState(
        targetValue = if (selected) 12.dp else 22.dp,
        animationSpec = AriaMotion.spatialFast(),
        label = "chipCorner",
    )
    val src = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(corner),
        color = bg,
        onClick = onClick,
        interactionSource = src,
        modifier = Modifier.expressivePressScale(0.93f, src),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun YTItemShelfCard(
    item: YTItem,
    onPlayTrack: (MediaMetadata) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    when (item) {
        is SongItem -> MediaCard(
            title = item.title,
            subtitle = item.artists.joinToString(", ") { it.name },
            thumbnailUrl = item.thumbnail.highResThumbnail(544),
            isRound = false,
            onClick = { onPlayTrack(item.toAriaMetadata()) },
        )
        is AlbumItem -> MediaCard(
            title = item.title,
            subtitle = listOfNotNull(item.artists?.joinToString(", ") { it.name }, item.year?.toString()).joinToString(" · "),
            thumbnailUrl = item.thumbnail.highResThumbnail(544),
            isRound = false,
            onClick = { onOpenAlbum(item.browseId) },
        )
        is ArtistItem -> MediaCard(
            title = item.title,
            subtitle = "Artist",
            thumbnailUrl = item.thumbnail.highResThumbnail(544),
            isRound = true,
            onClick = { onOpenArtist(item.id) },
        )
        is PlaylistItem -> MediaCard(
            title = item.title,
            subtitle = item.author?.name ?: "Playlist",
            thumbnailUrl = item.thumbnail.highResThumbnail(544),
            isRound = false,
            onClick = { onOpenPlaylist(item.id) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeHeroCarousel(
    smartMixes: List<SmartMix>,
    onPlayMix: (List<MediaMetadata>) -> Unit,
) {
    val state = rememberCarouselState { smartMixes.size }
    HorizontalCenteredHeroCarousel(
        state = state,
        itemSpacing = 10.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth().height(196.dp),
    ) { index ->
        val mix = smartMixes[index]
        Box(
            modifier = Modifier
                .fillMaxSize()
                .maskClip(RoundedCornerShape(30.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { onPlayMix(mix.tracks) },
        ) {
            ArtImage(
                url = mix.tracks.firstOrNull()?.thumbnailUrl,
                contentDescription = mix.title,
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to Color.Black.copy(alpha = 0.25f),
                            1.0f to Color.Black.copy(alpha = 0.82f),
                        ),
                    ),
            )
            M3EBadgeIconTile(
                icon = Icons.Rounded.PlayArrow,
                shape = M3EShapes.cookie4,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                size = 42.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(14.dp),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = mix.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${mix.subtitle} · ${mix.tracks.size} tracks",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeRecentCarousel(
    tracks: List<MediaMetadata>,
    onPlayTrack: (MediaMetadata) -> Unit,
) {
    val state = rememberCarouselState { tracks.size }
    HorizontalMultiBrowseCarousel(
        state = state,
        preferredItemWidth = 172.dp,
        itemSpacing = 10.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier.fillMaxWidth().height(178.dp),
    ) { index ->
        val track = tracks[index]
        Box(
            modifier = Modifier
                .fillMaxSize()
                .maskClip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable { onPlayTrack(track) },
        ) {
            ArtImage(
                url = track.thumbnailUrl,
                contentDescription = track.title,
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.35f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artistText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MediaCard(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    isRound: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    widthDp: Int = 148,
) {
    val src = remember { MutableInteractionSource() }
    val shape = if (isRound) M3EShapes.cookie9 else RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .width(widthDp.dp)
            .expressivePressScale(0.95f, src)
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        horizontalAlignment = if (isRound) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        ArtImage(
            url = thumbnailUrl,
            contentDescription = title,
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
