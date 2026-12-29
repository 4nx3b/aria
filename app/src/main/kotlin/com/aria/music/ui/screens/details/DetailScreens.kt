package com.aria.music.ui.screens.details

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.constants.PlaylistSort
import com.aria.music.data.db.PlaylistEntity
import com.aria.music.data.db.SongEntity
import com.aria.music.extensions.highResThumbnail
import com.aria.music.extensions.toAriaMetadata
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveSectionHeader
import com.aria.music.ui.components.M3ESplitAction
import com.aria.music.ui.components.M3ESplitPlayButton
import com.aria.music.ui.components.SwipeableTrackRow
import com.aria.music.ui.components.TrackRow
import com.aria.music.ui.components.groupedItemShape
import com.aria.music.ui.motion.AriaAmbientHeaderAura
import com.aria.music.ui.motion.M3EInteractiveMorphChip
import com.aria.music.ui.motion.ariaEntrance
import com.aria.music.ui.motion.m3ePressSquish
import com.aria.music.ui.screens.home.MediaCard
import com.aria.music.ui.theme.AriaMotion
import com.aria.music.ui.theme.rememberAnimatedArtworkColors
import com.aria.music.ui.viewmodel.DetailLoadState
import com.aria.music.ui.viewmodel.DetailViewModel
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem

@Composable
fun AlbumDetailScreen(
    browseId: String,
    viewModel: DetailViewModel,
    isSaved: Boolean,
    isPinned: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    cachedIds: Set<String>,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayTracks: (List<MediaMetadata>, Int, Boolean) -> Unit,
    onToggleSave: (title: String, artistName: String, artistId: String?, year: Int?, thumb: String?) -> Unit,
    onTogglePin: (title: String, subtitle: String, thumb: String?) -> Unit,
    onOpenArtist: (String) -> Unit,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    LaunchedEffect(browseId) { viewModel.loadAlbum(browseId) }
    val state by viewModel.album.collectAsState()

    when (val s = state) {
        is DetailLoadState.Loading -> DetailLoading(onBack)
        is DetailLoadState.Error -> DetailError(s.message, onBack) { viewModel.loadAlbum(browseId) }
        is DetailLoadState.Success -> {
            val page = s.data
            val album = page.album
            val thumb = album.thumbnail.highResThumbnail(1080)
            val artColors = rememberAnimatedArtworkColors(thumb, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface)
            val tracks = remember(page) { page.songs.map { it.toAriaMetadata() } }
            val artistName = album.artists?.joinToString(", ") { it.name }.orEmpty()
            val listState = rememberLazyListState()
            val showStickyBar by remember {
                derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 420 }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to artColors.midBackground.copy(alpha = 0.65f),
                            0.35f to MaterialTheme.colorScheme.surface,
                            1.0f to MaterialTheme.colorScheme.surface,
                        ),
                    ),
            ) {
                AriaAmbientHeaderAura(
                    primaryColor = artColors.primary,
                    secondaryColor = artColors.tertiary,
                    height = 280.dp,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                ) {
                    item(key = "album_header", contentType = "header") {
                        DetailHeroHeader(
                            title = album.title,
                            subtitle = listOfNotNull(artistName.ifBlank { null }, album.year?.toString(), formatTrackSummary(tracks)).joinToString(" · "),
                            thumbnailUrl = thumb,
                            isSaved = isSaved,
                            isPinned = isPinned,
                            scrollOffsetProvider = {
                                if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 600f
                            },
                            onBack = onBack,
                            onPlay = { onPlayTracks(tracks, 0, false) },
                            onShuffle = { onPlayTracks(tracks, 0, true) },
                            onToggleSave = { onToggleSave(album.title, artistName, album.artists?.firstOrNull()?.id, album.year, thumb) },
                            onTogglePin = { onTogglePin(album.title, artistName, thumb) },
                        )
                    }
                    itemsIndexed(
                        items = tracks,
                        key = { i, t -> "${i}_${t.id}" },
                        contentType = { _, _ -> "track" },
                    ) { idx, track ->
                        Surface(
                            shape = groupedItemShape(idx, tracks.size),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 1.dp),
                        ) {
                            TrackRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isPlaying = isPlaying && track.id == currentTrackId,
                                isCached = track.id in cachedIds,
                                trackNumber = idx + 1,
                                showArtwork = false,
                                onClick = { onPlayTracks(tracks, idx, false) },
                                onMoreClick = { onTrackMore(track) },
                            )
                        }
                    }
                }
                StickyDetailTopBar(
                    visible = showStickyBar,
                    title = album.title,
                    onBack = onBack,
                    onPlay = { onPlayTracks(tracks, 0, false) },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }
}

@Composable
fun ArtistDetailScreen(
    browseId: String,
    viewModel: DetailViewModel,
    isFollowed: Boolean,
    isPinned: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    cachedIds: Set<String>,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayTracks: (List<MediaMetadata>, Int, Boolean) -> Unit,
    onToggleFollow: (name: String, thumb: String?) -> Unit,
    onTogglePin: (name: String, thumb: String?) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    LaunchedEffect(browseId) { viewModel.loadArtist(browseId) }
    val state by viewModel.artist.collectAsState()

    when (val s = state) {
        is DetailLoadState.Loading -> DetailLoading(onBack)
        is DetailLoadState.Error -> DetailError(s.message, onBack) { viewModel.loadArtist(browseId) }
        is DetailLoadState.Success -> {
            val page = s.data
            val artist = page.artist
            val thumb = artist.thumbnail.highResThumbnail(1080)
            val artColors = rememberAnimatedArtworkColors(thumb, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface)
            val listState = rememberLazyListState()

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
            ) {
                item(key = "artist_header", contentType = "header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp),
                    ) {
                        ArtImage(
                            thumb,
                            artist.title,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val off = if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 600f
                                    translationY = off * 0.36f
                                    scaleX = 1f + (off / 2400f).coerceIn(0f, 0.14f)
                                    scaleY = 1f + (off / 2400f).coerceIn(0f, 0.14f)
                                },
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.28f),
                                        0.5f to artColors.deepBackground.copy(alpha = 0.35f),
                                        1.0f to MaterialTheme.colorScheme.surface,
                                    ),
                                ),
                        )
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(8.dp)
                                .align(Alignment.TopStart),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                        ) {
                            Text(artist.title, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                            page.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { onToggleFollow(artist.title, thumb) }) {
                                    Text(if (isFollowed) "Following" else "Follow")
                                }
                                FilledTonalButton(onClick = { onTogglePin(artist.title, thumb) }) {
                                    val pinAngle by animateFloatAsState(if (isPinned) 0f else 45f, AriaMotion.spatialFast(), label = "artistPinDeg")
                                    Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = pinAngle })
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isPinned) "Pinned" else "Pin")
                                }
                            }
                        }
                    }
                }

                page.sections.forEach { section ->
                    item(key = "asec_${section.title}", contentType = "section_header") {
                        ExpressiveSectionHeader(title = section.title)
                    }
                    val songs = section.items.filterIsInstance<SongItem>()
                    if (songs.size == section.items.size && songs.isNotEmpty()) {
                        val metas = songs.map { it.toAriaMetadata() }
                        itemsIndexed(
                            items = metas,
                            key = { i, t -> "${section.title}_${i}_${t.id}" },
                            contentType = { _, _ -> "track" },
                        ) { idx, track ->
                            TrackRow(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isPlaying = isPlaying && track.id == currentTrackId,
                                isCached = track.id in cachedIds,
                                onClick = { onPlayTracks(metas, idx, false) },
                                onMoreClick = { onTrackMore(track) },
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    } else {
                        item(key = "arow_${section.title}", contentType = "carousel") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(section.items, key = { "${section.title}_${it.id}" }, contentType = { "card" }) { item ->
                                    when (item) {
                                        is AlbumItem -> MediaCard(item.title, item.year?.toString() ?: "Album", item.thumbnail.highResThumbnail(544), false, { onOpenAlbum(item.browseId) })
                                        is ArtistItem -> MediaCard(item.title, "Artist", item.thumbnail.highResThumbnail(544), true, { onOpenArtist(item.id) })
                                        is PlaylistItem -> MediaCard(item.title, item.author?.name ?: "Playlist", item.thumbnail.highResThumbnail(544), false, { onOpenPlaylist(item.id) })
                                        is SongItem -> MediaCard(item.title, item.artists.joinToString(", ") { it.name }, item.thumbnail.highResThumbnail(544), false, { onPlayTracks(listOf(item.toAriaMetadata()), 0, false) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemotePlaylistDetailScreen(
    playlistId: String,
    viewModel: DetailViewModel,
    isPinned: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    swipeEnabled: Boolean,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayTracks: (List<MediaMetadata>, Int, Boolean) -> Unit,
    onPlayNextTracks: (List<MediaMetadata>) -> Unit,
    onAddTracksToQueue: (List<MediaMetadata>) -> Unit,
    onDownloadOffline: (List<MediaMetadata>) -> Unit,
    onSwipePlayNext: (MediaMetadata) -> Unit,
    onSwipeToggleLike: (MediaMetadata) -> Unit,
    onTogglePin: (title: String, subtitle: String, thumb: String?) -> Unit,
    onExportPlaylist: (fileName: String, body: String) -> Unit = { _, _ -> },
    onTrackMore: (MediaMetadata) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(playlistId) { viewModel.loadPlaylist(playlistId) }
    val state by viewModel.playlist.collectAsState()
    val loadingMore by viewModel.playlistLoadingMore.collectAsState()

    var sort by rememberSaveable(playlistId) { mutableStateOf(PlaylistSort.DEFAULT) }
    var searchOpen by rememberSaveable(playlistId) { mutableStateOf(false) }
    var query by rememberSaveable(playlistId) { mutableStateOf("") }
    var showOptionsSheet by remember { mutableStateOf(false) }

    when (val s = state) {
        is DetailLoadState.Loading -> DetailLoading(onBack)
        is DetailLoadState.Error -> DetailError(s.message, onBack) { viewModel.loadPlaylist(playlistId) }
        is DetailLoadState.Success -> {
            val page = s.data
            val pl = page.playlist
            val thumb = pl.thumbnail.highResThumbnail(1080)
            val artColors = rememberAnimatedArtworkColors(thumb, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface)
            val allTracks = remember(page.songs) { page.songs.map { it.toAriaMetadata() } }
            val visibleTracks = remember(allTracks, sort, query) {
                filterAndSortTracks(allTracks, query, sort)
            }
            val summary = listOfNotNull(pl.author?.name, formatTrackSummary(allTracks)).joinToString(" · ")
            val listState = rememberLazyListState()
            val showStickyBar by remember {
                derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 420 }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to artColors.midBackground.copy(alpha = 0.55f),
                            0.32f to MaterialTheme.colorScheme.surface,
                            1.0f to MaterialTheme.colorScheme.surface,
                        ),
                    ),
            ) {
                AriaAmbientHeaderAura(
                    primaryColor = artColors.primary,
                    secondaryColor = artColors.tertiary,
                    height = 280.dp,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 28.dp),
                ) {
                    item(key = "pl_hero", contentType = "header") {
                        PlaylistHeroAndControls(
                            title = pl.title,
                            subtitle = summary,
                            thumbnailUrl = thumb,
                            isPinned = isPinned,
                            loadingMore = loadingMore,
                            loadedCount = allTracks.size,
                            sort = sort,
                            searchOpen = searchOpen,
                            query = query,
                            scrollOffsetProvider = {
                                if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 600f
                            },
                            onBack = onBack,
                        onPlay = { onPlayTracks(visibleTracks, 0, false) },
                        onShuffle = { onPlayTracks(visibleTracks, 0, true) },
                        onToggleSearch = {
                            searchOpen = !searchOpen
                            if (!searchOpen) query = ""
                        },
                        onQueryChange = { query = it },
                        onSelectSort = { sort = it },
                        onTogglePin = { onTogglePin(pl.title, summary, thumb) },
                        onOpenOptions = { showOptionsSheet = true },
                    )
                }
                if (visibleTracks.isEmpty()) {
                    item(key = "pl_empty", contentType = "empty") {
                        Text(
                            if (query.isNotBlank()) "No tracks match \"$query\"" else "This playlist is empty",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                        )
                    }
                } else {
                    itemsIndexed(
                        items = visibleTracks,
                        key = { i, t -> "${t.id}_$i" },
                        contentType = { _, _ -> "track" },
                    ) { idx, track ->
                        SwipeableTrackRow(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            isPlaying = isPlaying && track.id == currentTrackId,
                            isLiked = track.id in likedIds,
                            isCached = track.id in cachedIds,
                            swipeEnabled = swipeEnabled,
                            onClick = { onPlayTracks(visibleTracks, idx, false) },
                            onSwipePlayNext = { onSwipePlayNext(track) },
                            onSwipeToggleLike = { onSwipeToggleLike(track) },
                            onMoreClick = { onTrackMore(track) },
                            modifier = Modifier.animateItem().padding(horizontal = 6.dp),
                        )
                    }
                }
                if (loadingMore) {
                    item(key = "pl_loading_footer", contentType = "loading") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LoadingIndicator(modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Loading more tracks (${allTracks.size} loaded)…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
                StickyDetailTopBar(
                    visible = showStickyBar,
                    title = pl.title,
                    onBack = onBack,
                    onPlay = { onPlayTracks(visibleTracks, 0, false) },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }

            if (showOptionsSheet) {
                ModalBottomSheet(onDismissRequest = { showOptionsSheet = false }) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(pl.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 10.dp))
                        val opts = listOf(
                            Triple(Icons.Rounded.QueuePlayNext, "Play next (${visibleTracks.size})") { showOptionsSheet = false; onPlayNextTracks(visibleTracks) },
                            Triple(Icons.Rounded.QueueMusic, "Add all to queue") { showOptionsSheet = false; onAddTracksToQueue(visibleTracks) },
                            Triple(Icons.Rounded.OfflinePin, "Save all offline") { showOptionsSheet = false; onDownloadOffline(visibleTracks) },
                            Triple(Icons.Rounded.PushPin, if (isPinned) "Unpin from Home" else "Pin to Home") { showOptionsSheet = false; onTogglePin(pl.title, summary, thumb) },
                            Triple(Icons.Rounded.Share, "Export .m3u8") {
                                showOptionsSheet = false
                                onExportPlaylist(
                                    com.aria.music.data.backup.PlaylistExportManager.sanitizeFileName(pl.title, "m3u8"),
                                    com.aria.music.data.backup.PlaylistExportManager.toM3u8(pl.title, visibleTracks),
                                )
                            },
                            Triple(Icons.Rounded.Share, "Export .json") {
                                showOptionsSheet = false
                                onExportPlaylist(
                                    com.aria.music.data.backup.PlaylistExportManager.sanitizeFileName(pl.title, "json"),
                                    com.aria.music.data.backup.PlaylistExportManager.toJson(pl.title, summary, visibleTracks),
                                )
                            },
                            Triple(Icons.Rounded.Share, "Export .csv") {
                                showOptionsSheet = false
                                onExportPlaylist(
                                    com.aria.music.data.backup.PlaylistExportManager.sanitizeFileName(pl.title, "csv"),
                                    com.aria.music.data.backup.PlaylistExportManager.toCsv(visibleTracks),
                                )
                            },
                            Triple(Icons.Rounded.Share, "Share playlist link") {
                                showOptionsSheet = false
                                val cleanId = playlistId.removePrefix("VL")
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "${pl.title}\nhttps://music.youtube.com/playlist?list=$cleanId")
                                }
                                context.startActivity(Intent.createChooser(share, "Share playlist"))
                            },
                        )
                        opts.forEachIndexed { idx, (icon, label, action) ->
                            PlaylistOptionRow(icon, label, groupedItemShape(idx, opts.size), false, action)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalPlaylistDetailScreen(
    playlist: PlaylistEntity?,
    songs: List<SongEntity>,
    currentTrackId: String?,
    isPlaying: Boolean,
    likedIds: Set<String>,
    cachedIds: Set<String>,
    swipeEnabled: Boolean,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayTracks: (List<MediaMetadata>, Int, Boolean) -> Unit,
    onPlayNextTracks: (List<MediaMetadata>) -> Unit,
    onAddTracksToQueue: (List<MediaMetadata>) -> Unit,
    onDownloadOffline: (List<MediaMetadata>) -> Unit,
    onSwipePlayNext: (MediaMetadata) -> Unit,
    onSwipeToggleLike: (MediaMetadata) -> Unit,
    onRenamePlaylist: (name: String, description: String) -> Unit,
    onUpdateTag: (String) -> Unit = {},
    onGenerateCover: (thumbUrls: List<String>, name: String) -> Unit = { _, _ -> },
    onExportPlaylist: (fileName: String, body: String) -> Unit = { _, _ -> },
    onReorderTracks: (List<String>) -> Unit,
    onRemoveTrack: (songId: String) -> Unit,
    onDeletePlaylist: () -> Unit,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    val allTracks = remember(songs) { songs.map { it.toMediaMetadata() } }
    val thumb = playlist?.thumbnailUrl ?: allTracks.firstOrNull()?.thumbnailUrl
    val artColors = rememberAnimatedArtworkColors(thumb, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surface)

    var sort by rememberSaveable(playlist?.id) { mutableStateOf(PlaylistSort.DEFAULT) }
    var searchOpen by rememberSaveable(playlist?.id) { mutableStateOf(false) }
    var query by rememberSaveable(playlist?.id) { mutableStateOf("") }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val visibleTracks = remember(allTracks, sort, query) {
        filterAndSortTracks(allTracks, query, sort)
    }
    val summary = buildString {
        append("${formatTrackSummary(allTracks)} · Local playlist")
        playlist?.description?.takeIf { it.isNotBlank() }?.let { append("\n$it") }
    }
    val listState = rememberLazyListState()
    val showStickyBar by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 420 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to artColors.midBackground.copy(alpha = 0.50f),
                    0.32f to MaterialTheme.colorScheme.surface,
                    1.0f to MaterialTheme.colorScheme.surface,
                ),
            ),
    ) {
        AriaAmbientHeaderAura(
            primaryColor = artColors.primary,
            secondaryColor = artColors.tertiary,
            height = 280.dp,
            modifier = Modifier.align(Alignment.TopCenter),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 28.dp),
        ) {
            item(key = "lpl_hero", contentType = "header") {
                PlaylistHeroAndControls(
                    title = playlist?.name ?: "Playlist",
                    subtitle = summary,
                    thumbnailUrl = thumb,
                    isPinned = false,
                    loadingMore = false,
                    loadedCount = allTracks.size,
                    sort = sort,
                    searchOpen = searchOpen,
                    query = query,
                    scrollOffsetProvider = {
                        if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset.toFloat() else 600f
                    },
                    onBack = onBack,
                onPlay = { onPlayTracks(visibleTracks, 0, false) },
                onShuffle = { onPlayTracks(visibleTracks, 0, true) },
                onToggleSearch = {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
                onQueryChange = { query = it },
                onSelectSort = { sort = it },
                onTogglePin = null,
                onOpenOptions = { showOptionsSheet = true },
            )
        }
        if (visibleTracks.isEmpty()) {
            item(key = "lpl_empty", contentType = "empty") {
                Text(
                    if (query.isNotBlank()) "No tracks match \"$query\"" else "Add songs from Search or any track menu",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        } else {
            val canReorder = sort == PlaylistSort.DEFAULT && query.isBlank() && visibleTracks.size > 1
            itemsIndexed(
                items = visibleTracks,
                key = { i, t -> "${t.id}_$i" },
                contentType = { _, _ -> "track" },
            ) { idx, track ->
                Row(
                    modifier = Modifier.animateItem().fillMaxWidth().padding(start = 6.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SwipeableTrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isLiked = track.id in likedIds,
                        isCached = track.id in cachedIds,
                        swipeEnabled = swipeEnabled,
                        onClick = { onPlayTracks(visibleTracks, idx, false) },
                        onSwipePlayNext = { onSwipePlayNext(track) },
                        onSwipeToggleLike = { onSwipeToggleLike(track) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.weight(1f),
                    )
                    if (canReorder) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = {
                                    val ids = allTracks.map { it.id }.toMutableList()
                                    if (idx > 0) {
                                        val tmp = ids[idx - 1]; ids[idx - 1] = ids[idx]; ids[idx] = tmp
                                        onReorderTracks(ids)
                                    }
                                },
                                enabled = idx > 0,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(14.dp))
                            }
                            IconButton(
                                onClick = {
                                    val ids = allTracks.map { it.id }.toMutableList()
                                    if (idx < ids.lastIndex) {
                                        val tmp = ids[idx + 1]; ids[idx + 1] = ids[idx]; ids[idx] = tmp
                                        onReorderTracks(ids)
                                    }
                                },
                                enabled = idx < allTracks.lastIndex,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    IconButton(onClick = { onRemoveTrack(track.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove from playlist", tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
        StickyDetailTopBar(
            visible = showStickyBar,
            title = playlist?.name ?: "Playlist",
            onBack = onBack,
            onPlay = { onPlayTracks(visibleTracks, 0, false) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    if (showOptionsSheet) {
        ModalBottomSheet(onDismissRequest = { showOptionsSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(playlist?.name ?: "Playlist", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 10.dp))
                val plTitle = playlist?.name ?: "Playlist"
                val opts = listOf(
                    Triple(Icons.Rounded.QueuePlayNext, "Play next (${visibleTracks.size})") { showOptionsSheet = false; onPlayNextTracks(visibleTracks) },
                    Triple(Icons.Rounded.QueueMusic, "Add all to queue") { showOptionsSheet = false; onAddTracksToQueue(visibleTracks) },
                    Triple(Icons.Rounded.OfflinePin, "Save all offline") { showOptionsSheet = false; onDownloadOffline(visibleTracks) },
                    Triple(Icons.Rounded.Edit, "Rename / Edit tag") { showOptionsSheet = false; showRenameDialog = true },
                    Triple(Icons.Rounded.Share, "Export .m3u8") {
                        showOptionsSheet = false
                        onExportPlaylist(
                            com.aria.music.data.backup.PlaylistExportManager.sanitizeFileName(plTitle, "m3u8"),
                            com.aria.music.data.backup.PlaylistExportManager.toM3u8(plTitle, visibleTracks),
                        )
                    },
                    Triple(Icons.Rounded.Share, "Export .json") {
                        showOptionsSheet = false
                        onExportPlaylist(
                            com.aria.music.data.backup.PlaylistExportManager.sanitizeFileName(plTitle, "json"),
                            com.aria.music.data.backup.PlaylistExportManager.toJson(plTitle, playlist?.description.orEmpty(), visibleTracks),
                        )
                    },
                    Triple(Icons.Rounded.Share, "Export .csv") {
                        showOptionsSheet = false
                        onExportPlaylist(
                            com.aria.music.data.backup.PlaylistExportManager.sanitizeFileName(plTitle, "csv"),
                            com.aria.music.data.backup.PlaylistExportManager.toCsv(visibleTracks),
                        )
                    },
                    Triple(Icons.Rounded.Share, "Generate custom cover") {
                        showOptionsSheet = false
                        onGenerateCover(visibleTracks.mapNotNull { it.thumbnailUrl }, plTitle)
                    },
                    Triple(Icons.Rounded.DeleteOutline, "Delete playlist") { showOptionsSheet = false; showDeleteConfirm = true },
                )
                opts.forEachIndexed { idx, (icon, label, action) ->
                    PlaylistOptionRow(icon, label, groupedItemShape(idx, opts.size), idx == opts.lastIndex, action)
                }
            }
        }
    }

    if (showRenameDialog) {
        var name by remember(playlist) { mutableStateOf(playlist?.name.orEmpty()) }
        var desc by remember(playlist) { mutableStateOf(playlist?.description.orEmpty()) }
        var tag by remember(playlist) { mutableStateOf(playlist?.tag.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Edit playlist & tag") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2)
                    OutlinedTextField(value = tag, onValueChange = { tag = it }, label = { Text("Tag (e.g. Workout, Chill, Focus)") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Workout", "Chill", "Focus", "Party", "Roadtrip", "Late Night").forEach { preset ->
                            val sel = tag.equals(preset, ignoreCase = true)
                            Surface(
                                shape = CircleShape,
                                color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                onClick = { tag = if (sel) "" else preset },
                            ) {
                                Text(preset, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onRenamePlaylist(name, desc)
                        onUpdateTag(tag)
                        showRenameDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete playlist?") },
            text = { Text("\"${playlist?.name ?: "This playlist"}\" will be removed from your local library.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDeletePlaylist()
                    onBack()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PlaylistHeroAndControls(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    isPinned: Boolean,
    loadingMore: Boolean,
    loadedCount: Int,
    sort: PlaylistSort,
    searchOpen: Boolean,
    query: String,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectSort: (PlaylistSort) -> Unit,
    onTogglePin: (() -> Unit)?,
    onOpenOptions: () -> Unit,
    scrollOffsetProvider: () -> Float = { 0f },
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Row {
                if (onTogglePin != null) {
                    val pinAngle by animateFloatAsState(if (isPinned) 0f else 45f, AriaMotion.spatialFast(), label = "plPinDeg")
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pin",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.graphicsLayer { rotationZ = pinAngle },
                        )
                    }
                }
                IconButton(onClick = onOpenOptions, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options")
                }
            }
        }
        ArtImage(
            url = thumbnailUrl,
            contentDescription = title,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .ariaEntrance(0)
                .size(204.dp)
                .graphicsLayer {
                    val off = scrollOffsetProvider()
                    translationY = off * 0.25f
                    val s = (1f - off / 1600f).coerceIn(0.84f, 1f)
                    scaleX = s
                    scaleY = s
                    alpha = (1f - off / 900f).coerceIn(0.35f, 1f)
                },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.ariaEntrance(1),
        )
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)

        AnimatedVisibility(visible = loadingMore, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LoadingIndicator(modifier = Modifier.size(16.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        "Loading full playlist ($loadedCount)…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            M3ESplitPlayButton(
                primaryLabel = "Play",
                primaryIcon = Icons.Rounded.PlayArrow,
                onPrimaryClick = onPlay,
                menuActions = listOf(
                    M3ESplitAction("Shuffle playlist", Icons.Rounded.Shuffle, onShuffle),
                    M3ESplitAction("Playlist options", Icons.Rounded.MoreVert, onOpenOptions),
                ),
            )
            FilledTonalIconButton(onClick = onToggleSearch, modifier = Modifier.size(46.dp)) {
                Icon(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, contentDescription = "Filter tracks")
            }
        }

        AnimatedVisibility(
            visible = searchOpen,
            enter = expandVertically(AriaMotion.spatialFast()) + fadeIn(),
            exit = shrinkVertically(AriaMotion.spatialFast()) + fadeOut(),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Filter in playlist…") },
                singleLine = true,
                shape = CircleShape,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = if (query.isNotEmpty()) {
                    { IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Rounded.Close, "Clear") } }
                } else null,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }

        // Sort Chips Row (spring corner morph + bounce pop + press squish)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlaylistSort.entries.forEach { option ->
                M3EInteractiveMorphChip(
                    label = option.label,
                    selected = sort == option,
                    onClick = { onSelectSort(option) },
                )
            }
        }
    }
}

@Composable
private fun StickyDetailTopBar(
    visible: Boolean,
    title: String,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playSrc = remember { MutableInteractionSource() }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(AriaMotion.spatialFast()) { -it } + fadeIn(),
        exit = slideOutVertically(AriaMotion.spatialFast()) { -it } + fadeOut(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                )
                FilledTonalIconButton(
                    onClick = onPlay,
                    interactionSource = playSrc,
                    modifier = Modifier.size(42.dp).m3ePressSquish(playSrc, pressedScale = 0.88f),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play all")
                }
            }
        }
    }
}

@Composable
private fun PlaylistOptionRow(
    icon: ImageVector,
    label: String,
    shape: RoundedCornerShape,
    destructive: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val textColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val src = remember { MutableInteractionSource() }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        onClick = onClick,
        interactionSource = src,
        modifier = Modifier.fillMaxWidth().m3ePressSquish(src, pressedScale = 0.97f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            Text(label, style = MaterialTheme.typography.bodyLarge, color = textColor)
        }
    }
}

private fun filterAndSortTracks(
    tracks: List<MediaMetadata>,
    query: String,
    sort: PlaylistSort,
): List<MediaMetadata> {
    val filtered = if (query.isBlank()) tracks else {
        val q = query.trim().lowercase()
        tracks.filter {
            it.title.lowercase().contains(q) ||
                it.artistText.lowercase().contains(q) ||
                (it.album?.title?.lowercase()?.contains(q) == true)
        }
    }
    return when (sort) {
        PlaylistSort.DEFAULT -> filtered
        PlaylistSort.TITLE -> filtered.sortedBy { it.title.lowercase() }
        PlaylistSort.ARTIST -> filtered.sortedBy { it.artistText.lowercase() }
        PlaylistSort.DURATION_ASC -> filtered.sortedBy { if (it.duration > 0) it.duration else Int.MAX_VALUE }
        PlaylistSort.DURATION_DESC -> filtered.sortedByDescending { it.duration }
        PlaylistSort.REVERSE -> filtered.reversed()
    }
}

private fun formatTrackSummary(tracks: List<MediaMetadata>): String {
    val totalSec = tracks.sumOf { it.duration.coerceAtLeast(0).toLong() }
    val countText = "${tracks.size} ${if (tracks.size == 1) "track" else "tracks"}"
    if (totalSec <= 0L) return countText
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val durText = if (hrs > 0) "${hrs}h ${mins}m" else "${mins} min"
    return "$countText · $durText"
}

@Composable
fun BrowseMoodScreen(
    browseId: String,
    params: String?,
    viewModel: DetailViewModel,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayTrack: (MediaMetadata) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
) {
    LaunchedEffect(browseId, params) { viewModel.loadBrowse(browseId, params) }
    val state by viewModel.browse.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Text(
                (state as? DetailLoadState.Success)?.data?.title ?: "Explore",
                style = MaterialTheme.typography.titleLarge,
            )
        }
        when (val s = state) {
            is DetailLoadState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ContainedLoadingIndicator() }
            is DetailLoadState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(s.message) }
            is DetailLoadState.Success -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    s.data.items.forEach { group ->
                        group.title?.let { title ->
                            item(key = "bhdr_$title", contentType = "section_header") { ExpressiveSectionHeader(title = title) }
                        }
                        item(key = "brow_${group.title}_${group.items.size}", contentType = "carousel") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(group.items, key = { it.id }, contentType = { "card" }) { item ->
                                    when (item) {
                                        is SongItem -> MediaCard(item.title, item.artists.joinToString(", ") { it.name }, item.thumbnail.highResThumbnail(544), false, { onPlayTrack(item.toAriaMetadata()) })
                                        is AlbumItem -> MediaCard(item.title, item.artists?.joinToString(", ") { it.name }.orEmpty(), item.thumbnail.highResThumbnail(544), false, { onOpenAlbum(item.browseId) })
                                        is ArtistItem -> MediaCard(item.title, "Artist", item.thumbnail.highResThumbnail(544), true, { onOpenArtist(item.id) })
                                        is PlaylistItem -> MediaCard(item.title, item.author?.name ?: "Playlist", item.thumbnail.highResThumbnail(544), false, { onOpenPlaylist(item.id) })
                                    }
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
private fun DetailHeroHeader(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    isSaved: Boolean?,
    isPinned: Boolean,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onToggleSave: () -> Unit,
    onTogglePin: () -> Unit,
    scrollOffsetProvider: () -> Float = { 0f },
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Row {
                if (isSaved != null) {
                    IconButton(onClick = onToggleSave, modifier = Modifier.size(48.dp)) {
                        Icon(if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, contentDescription = "Save")
                    }
                }
                val pinAngle by animateFloatAsState(if (isPinned) 0f else 45f, AriaMotion.spatialFast(), label = "detailPinDeg")
                IconButton(onClick = onTogglePin, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = "Pin",
                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { rotationZ = pinAngle },
                    )
                }
            }
        }
        ArtImage(
            url = thumbnailUrl,
            contentDescription = title,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .ariaEntrance(0)
                .size(210.dp)
                .graphicsLayer {
                    val off = scrollOffsetProvider()
                    translationY = off * 0.25f
                    val s = (1f - off / 1600f).coerceIn(0.84f, 1f)
                    scaleX = s
                    scaleY = s
                    alpha = (1f - off / 900f).coerceIn(0.35f, 1f)
                },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.ariaEntrance(1),
        )
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(14.dp))
        M3ESplitPlayButton(
            primaryLabel = "Play",
            primaryIcon = Icons.Rounded.PlayArrow,
            onPrimaryClick = onPlay,
            menuActions = listOf(
                M3ESplitAction("Shuffle album", Icons.Rounded.Shuffle, onShuffle),
            ),
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DetailLoading(onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        ContainedLoadingIndicator(modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
private fun DetailError(message: String, onBack: () -> Unit, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onBack) { Text("Back") }
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}
