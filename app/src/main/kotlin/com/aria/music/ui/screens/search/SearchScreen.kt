package com.aria.music.ui.screens.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.data.recommendation.RecommendationEngine
import com.aria.music.extensions.highResThumbnail
import com.aria.music.extensions.toAriaMetadata
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveSectionHeader
import com.aria.music.ui.components.M3EBadgeIconTile
import com.aria.music.ui.components.M3EShapes
import com.aria.music.ui.components.TrackRow
import com.aria.music.ui.components.expressivePressScale
import com.aria.music.ui.motion.AriaAmbientHeaderAura
import com.aria.music.ui.motion.M3EInteractiveMorphChip
import com.aria.music.ui.motion.ariaEntrance
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.viewmodel.AriaSearchFilter
import com.aria.music.ui.viewmodel.SearchViewModel
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem

private val MoodGradients = listOf(
    listOf(Color(0xFFFF5C8A), Color(0xFFB33971)),
    listOf(Color(0xFF7C4DFF), Color(0xFF3F51B5)),
    listOf(Color(0xFF00BFA5), Color(0xFF00695C)),
    listOf(Color(0xFFFF9100), Color(0xFFE65100)),
    listOf(Color(0xFF2979FF), Color(0xFF1A237E)),
    listOf(Color(0xFFEC407A), Color(0xFF880E4F)),
    listOf(Color(0xFF26A69A), Color(0xFF004D40)),
    listOf(Color(0xFFAB47BC), Color(0xFF4A148C)),
)

@Composable
fun SearchScreen(
    searchViewModel: SearchViewModel,
    currentTrackId: String?,
    isPlaying: Boolean,
    cachedIds: Set<String>,
    aiFilterEnabled: Boolean = false,
    bottomPadding: PaddingValues,
    onPlayTrack: (MediaMetadata) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onOpenBrowse: (String, String?) -> Unit,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    val context = LocalContext.current
    val state by searchViewModel.state.collectAsState()
    val history by searchViewModel.history.collectAsState()
    val focusManager = LocalFocusManager.current
    var searchFocused by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                searchViewModel.onQueryChange(spoken)
                searchViewModel.submitSearch(spoken)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AriaAmbientHeaderAura(
            primaryColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.tertiary,
            height = 220.dp,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .imePadding(),
        ) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.ariaEntrance(0).padding(start = 20.dp, top = 16.dp, bottom = 10.dp),
        )

        // Expressive M3E Pill Search Bar with tactile focus lift & icon tilt
        val searchScale by animateFloatAsState(
            targetValue = if (searchFocused) 1.016f else 1.0f,
            animationSpec = AriaMotion.spatialFast(),
            label = "searchFocusScale",
        )
        val searchIconTilt by animateFloatAsState(
            targetValue = if (searchFocused) -12f else 0f,
            animationSpec = AriaMotion.spatialFast(),
            label = "searchIconTilt",
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = if (searchFocused) 6.dp else 3.dp,
            modifier = Modifier
                .ariaEntrance(1)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(58.dp)
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                },
        ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.graphicsLayer { rotationZ = searchIconTilt },
                )
                Spacer(Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (state.query.isEmpty()) {
                        Text(
                            "Songs, artists, albums, lyrics...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = state.query,
                        onValueChange = searchViewModel::onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                searchViewModel.submitSearch()
                            },
                        ),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { searchFocused = it.isFocused },
                    )
                }
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { searchViewModel.onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                    }
                } else {
                    IconButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Search Aria by voice")
                                }
                                voiceLauncher.launch(intent)
                            }.onFailure {
                                Toast.makeText(context, "Voice search unavailable on this device", Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Voice search", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Filter Chips when searching
        if (state.submitted || state.query.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AriaSearchFilter.entries, key = { it.name }) { filter ->
                    M3EInteractiveMorphChip(
                        label = filter.label,
                        selected = state.activeFilter == filter,
                        onClick = { searchViewModel.setFilter(filter) },
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
        ) {
            when {
                state.loading -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }
                }
                state.submitted && state.summary != null -> {
                    state.summary!!.summaries.forEachIndexed { sIdx, summary ->
                        item(key = "sum_hdr_${sIdx}_${summary.title}", contentType = "section_header") {
                            ExpressiveSectionHeader(title = summary.title)
                        }
                        val visibleItems = if (aiFilterEnabled) {
                            summary.items.filterNot { item -> item is SongItem && RecommendationEngine.isLowEffortOrAiSpam(item.title, item.artists.joinToString(", ") { it.name }) }
                        } else summary.items
                        itemsIndexed(
                            visibleItems,
                            key = { idx, item -> "sum_${sIdx}_${idx}_${item.id}" },
                            contentType = { _, _ -> "result" },
                        ) { _, item ->
                            SearchResultItemRow(
                                item = item,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                cachedIds = cachedIds,
                                onPlayTrack = onPlayTrack,
                                onOpenAlbum = onOpenAlbum,
                                onOpenArtist = onOpenArtist,
                                onOpenPlaylist = onOpenPlaylist,
                                onTrackMore = onTrackMore,
                            )
                        }
                    }
                }
                state.submitted && state.items.isNotEmpty() -> {
                    val visibleItems = if (aiFilterEnabled) {
                        state.items.filterNot { item -> item is SongItem && RecommendationEngine.isLowEffortOrAiSpam(item.title, item.artists.joinToString(", ") { it.name }) }
                    } else state.items
                    itemsIndexed(
                        visibleItems,
                        key = { idx, item -> "res_${idx}_${item.id}" },
                        contentType = { _, _ -> "result" },
                    ) { _, item ->
                        SearchResultItemRow(
                            item = item,
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
                            cachedIds = cachedIds,
                            onPlayTrack = onPlayTrack,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onOpenPlaylist = onOpenPlaylist,
                            onTrackMore = onTrackMore,
                        )
                    }
                }
                state.submitted && state.error != null -> {
                    item {
                        Text(
                            state.error.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
                state.query.isNotBlank() && state.suggestions != null -> {
                    items(state.suggestions!!.queries) { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    focusManager.clearFocus()
                                    searchViewModel.submitSearch(suggestion)
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(16.dp))
                            Text(suggestion, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { searchViewModel.onQueryChange(suggestion) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.NorthWest, contentDescription = "Fill query", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    itemsIndexed(
                        state.suggestions!!.recommendedItems,
                        key = { idx, item -> "sug_${idx}_${item.id}" },
                        contentType = { _, _ -> "result" },
                    ) { _, item ->
                        SearchResultItemRow(
                            item = item,
                            currentTrackId = currentTrackId,
                            isPlaying = isPlaying,
                            cachedIds = cachedIds,
                            onPlayTrack = onPlayTrack,
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onOpenPlaylist = onOpenPlaylist,
                            onTrackMore = onTrackMore,
                        )
                    }
                }
                else -> {
                    if (history.isNotEmpty()) {
                        item {
                            ExpressiveSectionHeader(
                                title = "Recent searches",
                                actionLabel = "Clear",
                                onAction = searchViewModel::clearHistory,
                            )
                        }
                        items(history, key = { it.query }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        searchViewModel.submitSearch(entry.query)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(14.dp))
                                Text(entry.query, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { searchViewModel.deleteHistoryItem(entry.query) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    // Podcasts browse shortcut with organic VerySunny M3E badge
                    item(key = "podcasts_shortcut", contentType = "banner") {
                        val podSrc = remember { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = { onOpenBrowse("FEmusic_podcasts", null) },
                            interactionSource = podSrc,
                            modifier = Modifier
                                .ariaEntrance(2)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .m3ePressSquish(podSrc, pressedScale = 0.96f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                M3EBadgeIconTile(
                                    icon = Icons.Rounded.Podcasts,
                                    shape = M3EShapes.verySunny,
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    size = 46.dp,
                                    iconSize = 22.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Podcasts & Episodes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Text("Browse YouTube Music shows & spoken audio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                                }
                            }
                        }
                    }
                    if (state.moodsAndGenres.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(6.dp))
                            ExpressiveSectionHeader(title = "Explore moods & genres")
                        }
                        val allItems = state.moodsAndGenres.flatMap { it.items }
                        itemsIndexed(
                            allItems.chunked(2),
                            key = { rowIdx, pair -> "moodrow_${rowIdx}_${pair.firstOrNull()?.title}" },
                            contentType = { _, _ -> "mood_pair" },
                        ) { rowIdx, pair ->
                            Row(
                                modifier = Modifier
                                    .ariaEntrance(rowIdx.coerceAtMost(6) + 2)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEachIndexed { idx, mood ->
                                    val paletteSlot = (rowIdx * 2 + idx).mod(3)
                                    val containerCol = when (paletteSlot) {
                                        0 -> MaterialTheme.colorScheme.primaryContainer
                                        1 -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.tertiaryContainer
                                    }
                                    val contentCol = when (paletteSlot) {
                                        0 -> MaterialTheme.colorScheme.onPrimaryContainer
                                        1 -> MaterialTheme.colorScheme.onSecondaryContainer
                                        else -> MaterialTheme.colorScheme.onTertiaryContainer
                                    }
                                    val decoColor = when (paletteSlot) {
                                        0 -> MaterialTheme.colorScheme.primary
                                        1 -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                    val decoShape = M3EShapes.decorativeFor(rowIdx * 2 + idx)
                                    val moodSrc = remember { MutableInteractionSource() }
                                    val moodPressed by moodSrc.collectIsPressedAsState()
                                    val moodRot by animateFloatAsState(
                                        targetValue = (rowIdx * 17 + idx * 29).toFloat() + if (moodPressed) 28f else 0f,
                                        animationSpec = AriaMotion.spatialFast(),
                                        label = "moodRot",
                                    )
                                    val moodDecoScale by animateFloatAsState(
                                        targetValue = if (moodPressed) 1.18f else 1.0f,
                                        animationSpec = AriaMotion.spatialFast(),
                                        label = "moodDecoScale",
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = containerCol,
                                        onClick = { onOpenBrowse(mood.endpoint.browseId, mood.endpoint.params) },
                                        interactionSource = moodSrc,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(86.dp)
                                            .m3ePressSquish(moodSrc, pressedScale = 0.94f),
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .align(Alignment.TopEnd)
                                                    .graphicsLayer {
                                                        translationX = 16f
                                                        translationY = -12f
                                                        rotationZ = moodRot
                                                        scaleX = moodDecoScale
                                                        scaleY = moodDecoScale
                                                        alpha = if (moodPressed) 0.34f else 0.22f
                                                    }
                                                    .clip(decoShape)
                                                    .background(decoColor),
                                            )
                                            Text(
                                                text = mood.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = contentCol,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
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
        }
    }
    }
}

@Composable
private fun SearchResultItemRow(
    item: YTItem,
    currentTrackId: String?,
    isPlaying: Boolean,
    cachedIds: Set<String>,
    onPlayTrack: (MediaMetadata) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    when (item) {
        is SongItem -> {
            val meta = item.toAriaMetadata()
            TrackRow(
                track = meta,
                isCurrent = meta.id == currentTrackId,
                isPlaying = isPlaying && meta.id == currentTrackId,
                isCached = meta.id in cachedIds,
                onClick = { onPlayTrack(meta) },
                onMoreClick = { onTrackMore(meta) },
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        is AlbumItem -> {
            EntityResultRow(
                title = item.title,
                subtitle = "Album · ${item.artists?.joinToString(", ") { it.name }.orEmpty()}",
                thumbnailUrl = item.thumbnail.highResThumbnail(544),
                isRound = false,
                onClick = { onOpenAlbum(item.browseId) },
            )
        }
        is ArtistItem -> {
            EntityResultRow(
                title = item.title,
                subtitle = "Artist",
                thumbnailUrl = item.thumbnail.highResThumbnail(544),
                isRound = true,
                onClick = { onOpenArtist(item.id) },
            )
        }
        is PlaylistItem -> {
            EntityResultRow(
                title = item.title,
                subtitle = "Playlist · ${item.author?.name.orEmpty()}",
                thumbnailUrl = item.thumbnail.highResThumbnail(544),
                isRound = false,
                onClick = { onOpenPlaylist(item.id) },
            )
        }
    }
}

@Composable
private fun EntityResultRow(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    isRound: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtImage(
            url = thumbnailUrl,
            contentDescription = title,
            shape = if (isRound) M3EShapes.cookie9 else RoundedCornerShape(14.dp),
            modifier = Modifier.size(52.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
