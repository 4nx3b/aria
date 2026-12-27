package com.aria.music.ui.screens.details

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.data.db.PlaylistEntity
import com.aria.music.data.db.SongEntity
import com.aria.music.extensions.highResThumbnail
import com.aria.music.extensions.toAriaMetadata
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveSectionHeader
import com.aria.music.ui.components.TrackRow
import com.aria.music.ui.screens.home.MediaCard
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
            val tracks = page.songs.map { it.toAriaMetadata() }
            val artistName = album.artists?.joinToString(", ") { it.name }.orEmpty()

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to artColors.midBackground.copy(alpha = 0.65f),
                            0.35f to MaterialTheme.colorScheme.surface,
                            1.0f to MaterialTheme.colorScheme.surface,
                        ),
                    ),
                contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
            ) {
                item {
                    DetailHeroHeader(
                        title = album.title,
                        subtitle = listOfNotNull(artistName.ifBlank { null }, album.year?.toString(), "${tracks.size} songs").joinToString(" · "),
                        thumbnailUrl = thumb,
                        isSaved = isSaved,
                        isPinned = isPinned,
                        onBack = onBack,
                        onPlay = { onPlayTracks(tracks, 0, false) },
                        onShuffle = { onPlayTracks(tracks, 0, true) },
                        onToggleSave = { onToggleSave(album.title, artistName, album.artists?.firstOrNull()?.id, album.year, thumb) },
                        onTogglePin = { onTogglePin(album.title, artistName, thumb) },
                    )
                }
                itemsIndexed(tracks, key = { i, t -> "${i}_${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isCached = track.id in cachedIds,
                        trackNumber = idx + 1,
                        showArtwork = false,
                        onClick = { onPlayTracks(tracks, idx, false) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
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

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp),
                    ) {
                        ArtImage(thumb, artist.title, shape = RoundedCornerShape(0.dp), modifier = Modifier.fillMaxSize())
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
                                    Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isPinned) "Pinned" else "Pin")
                                }
                            }
                        }
                    }
                }

                page.sections.forEach { section ->
                    item(key = "asec_${section.title}") {
                        ExpressiveSectionHeader(title = section.title)
                    }
                    val songs = section.items.filterIsInstance<SongItem>()
                    if (songs.size == section.items.size && songs.isNotEmpty()) {
                        val metas = songs.map { it.toAriaMetadata() }
                        itemsIndexed(metas, key = { i, t -> "${section.title}_${i}_${t.id}" }) { idx, track ->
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
                        item(key = "arow_${section.title}") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(section.items, key = { "${section.title}_${it.id}" }) { item ->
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

@Composable
fun RemotePlaylistDetailScreen(
    playlistId: String,
    viewModel: DetailViewModel,
    isPinned: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    cachedIds: Set<String>,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayTracks: (List<MediaMetadata>, Int, Boolean) -> Unit,
    onTogglePin: (title: String, subtitle: String, thumb: String?) -> Unit,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    LaunchedEffect(playlistId) { viewModel.loadPlaylist(playlistId) }
    val state by viewModel.playlist.collectAsState()

    when (val s = state) {
        is DetailLoadState.Loading -> DetailLoading(onBack)
        is DetailLoadState.Error -> DetailError(s.message, onBack) { viewModel.loadPlaylist(playlistId) }
        is DetailLoadState.Success -> {
            val page = s.data
            val pl = page.playlist
            val thumb = pl.thumbnail.highResThumbnail(1080)
            val tracks = page.songs.map { it.toAriaMetadata() }
            val subtitle = listOfNotNull(pl.author?.name, "${tracks.size} tracks").joinToString(" · ")

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
            ) {
                item {
                    DetailHeroHeader(
                        title = pl.title,
                        subtitle = subtitle,
                        thumbnailUrl = thumb,
                        isSaved = null,
                        isPinned = isPinned,
                        onBack = onBack,
                        onPlay = { onPlayTracks(tracks, 0, false) },
                        onShuffle = { onPlayTracks(tracks, 0, true) },
                        onToggleSave = {},
                        onTogglePin = { onTogglePin(pl.title, subtitle, thumb) },
                    )
                }
                itemsIndexed(tracks, key = { i, t -> "${i}_${t.id}" }) { idx, track ->
                    TrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isCached = track.id in cachedIds,
                        onClick = { onPlayTracks(tracks, idx, false) },
                        onMoreClick = { onTrackMore(track) },
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun LocalPlaylistDetailScreen(
    playlist: PlaylistEntity?,
    songs: List<SongEntity>,
    currentTrackId: String?,
    isPlaying: Boolean,
    cachedIds: Set<String>,
    bottomPadding: PaddingValues,
    onBack: () -> Unit,
    onPlayTracks: (List<MediaMetadata>, Int, Boolean) -> Unit,
    onDeletePlaylist: () -> Unit,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    val tracks = songs.map { it.toMediaMetadata() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
    ) {
        item {
            DetailHeroHeader(
                title = playlist?.name ?: "Playlist",
                subtitle = "${tracks.size} tracks · Local playlist",
                thumbnailUrl = playlist?.thumbnailUrl ?: tracks.firstOrNull()?.thumbnailUrl,
                isSaved = null,
                isPinned = false,
                onBack = onBack,
                onPlay = { onPlayTracks(tracks, 0, false) },
                onShuffle = { onPlayTracks(tracks, 0, true) },
                onToggleSave = {},
                onTogglePin = {},
                extraAction = {
                    IconButton(onClick = {
                        onDeletePlaylist()
                        onBack()
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = MaterialTheme.colorScheme.error)
                    }
                },
            )
        }
        itemsIndexed(tracks, key = { i, t -> "${i}_${t.id}" }) { idx, track ->
            TrackRow(
                track = track,
                isCurrent = track.id == currentTrackId,
                isPlaying = isPlaying && track.id == currentTrackId,
                isCached = track.id in cachedIds,
                onClick = { onPlayTracks(tracks, idx, false) },
                onMoreClick = { onTrackMore(track) },
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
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
                            item(key = "bhdr_$title") { ExpressiveSectionHeader(title = title) }
                        }
                        item(key = "brow_${group.title}_${group.items.size}") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(group.items, key = { it.id }) { item ->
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
    extraAction: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Row {
                if (isSaved != null) {
                    IconButton(onClick = onToggleSave) {
                        Icon(if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, contentDescription = "Save")
                    }
                }
                IconButton(onClick = onTogglePin) {
                    Icon(Icons.Rounded.PushPin, contentDescription = "Pin", tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                extraAction?.invoke()
            }
        }
        ArtImage(
            url = thumbnailUrl,
            contentDescription = title,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.size(210.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onPlay, shape = CircleShape) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Play")
            }
            FilledTonalButton(onClick = onShuffle, shape = CircleShape) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Shuffle")
            }
        }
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
