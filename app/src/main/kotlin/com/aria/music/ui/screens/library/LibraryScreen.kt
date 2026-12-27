package com.aria.music.ui.screens.library

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aria.music.constants.LibrarySort
import com.aria.music.data.db.FollowedArtistEntity
import com.aria.music.data.db.PlayEventEntity
import com.aria.music.data.db.PlaylistWithCount
import com.aria.music.data.db.SavedAlbumEntity
import com.aria.music.data.db.SongEntity
import com.aria.music.extensions.highResThumbnail
import com.aria.music.models.AccountProfile
import com.aria.music.models.MediaMetadata
import com.aria.music.ui.components.ArtImage
import com.aria.music.ui.components.ExpressiveSectionHeader
import com.aria.music.ui.components.SwipeableTrackRow
import com.aria.music.ui.components.TrackRow
import com.aria.music.ui.components.expressivePressScale
import com.aria.music.ui.motion.AriaAmbientHeaderAura
import com.aria.music.ui.motion.AriaRollingText
import com.aria.music.ui.motion.ariaEntrance
import com.aria.music.ui.theme.AriaMotion
import com.music.innertube.models.PlaylistItem

private enum class LibraryTab(val label: String) {
    ALL("All"),
    LIKED("Liked"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    LOCAL("Local"),
    HISTORY("History"),
}

@Composable
fun LibraryScreen(
    account: AccountProfile,
    likedSongs: List<SongEntity>,
    playlists: List<PlaylistWithCount>,
    remotePlaylists: List<PlaylistItem>,
    savedAlbums: List<SavedAlbumEntity>,
    followedArtists: List<FollowedArtistEntity>,
    history: List<PlayEventEntity>,
    localTracks: List<MediaMetadata>,
    localScanning: Boolean,
    currentTrackId: String?,
    isPlaying: Boolean,
    cachedIds: Set<String>,
    bottomPadding: PaddingValues,
    onPlayTracks: (List<MediaMetadata>, Int, Boolean) -> Unit,
    onOpenLocalPlaylist: (String) -> Unit,
    onOpenRemotePlaylist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onCreatePlaylist: (String, String) -> Unit,
    onImportPlaylistUrl: suspend (String, (String) -> Unit) -> Result<String> = { _, _ -> Result.failure(IllegalStateException("Unavailable")) },
    onOpenDownloads: () -> Unit = {},
    onScanLocalMusic: () -> Unit,
    onSwipePlayNext: (MediaMetadata) -> Unit,
    onSwipeToggleLike: (MediaMetadata) -> Unit,
    swipeEnabled: Boolean,
    likedIds: Set<String>,
    onTrackMore: (MediaMetadata) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by rememberSaveable { mutableStateOf(LibraryTab.ALL) }
    var sortMode by rememberSaveable { mutableStateOf(LibrarySort.RECENT) }
    var selectedTag by rememberSaveable { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showPermRationale by remember { mutableStateOf(false) }
    var permPermanentlyDenied by remember { mutableStateOf(false) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    // 3-state runtime permission flow per android-permissions-security skill
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permPermanentlyDenied = false
            onScanLocalMusic()
        } else {
            val activity = context as? ComponentActivity
            permPermanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, audioPermission)
        }
    }

    fun requestOrScanLocal() {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        val activity = context as? ComponentActivity
        when {
            granted -> {
                permPermanentlyDenied = false
                onScanLocalMusic()
            }
            activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, audioPermission) -> {
                showPermRationale = true
            }
            permPermanentlyDenied -> {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(intent)
            }
            else -> permissionLauncher.launch(audioPermission)
        }
    }

    val sortedLiked = remember(likedSongs, sortMode) {
        when (sortMode) {
            LibrarySort.RECENT -> likedSongs
            LibrarySort.TITLE -> likedSongs.sortedBy { it.title.lowercase() }
            LibrarySort.ARTIST -> likedSongs.sortedBy { it.artistsJson.lowercase() }
            LibrarySort.MOST_PLAYED -> likedSongs.sortedByDescending { it.playCount }
        }
    }
    val distinctTags = remember(playlists) {
        playlists.mapNotNull { it.playlist.tag.trim().takeIf { t -> t.isNotEmpty() } }.distinct()
    }
    val visiblePlaylists = remember(playlists, selectedTag) {
        if (selectedTag == "All") playlists
        else playlists.filter { it.playlist.tag.equals(selectedTag, ignoreCase = true) }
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
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            Row(
                modifier = Modifier
                    .ariaEntrance(0)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
            Text(text = "Library", style = MaterialTheme.typography.displayMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, onClick = onOpenDownloads) {
                    Icon(Icons.Rounded.Download, contentDescription = "Offline downloads", modifier = Modifier.padding(9.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, onClick = { showImportDialog = true }) {
                    Icon(Icons.Rounded.Link, contentDescription = "Import playlist URL", modifier = Modifier.padding(9.dp).size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    onClick = { showCreateDialog = true },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("New", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryTab.entries, key = { it.name }) { tab ->
                val selected = activeTab == tab
                val corner by animateDpAsState(if (selected) 12.dp else 20.dp, AriaMotion.spatialFast(), label = "libTabCorner")
                val bg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    AriaMotion.effects(),
                    label = "libTabBg",
                )
                val fg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    AriaMotion.effects(),
                    label = "libTabFg",
                )
                val src = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(corner),
                    color = bg,
                    onClick = { activeTab = tab },
                    interactionSource = src,
                    modifier = Modifier.expressivePressScale(0.93f, src),
                ) {
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Liked Music Hero Card
            if (activeTab == LibraryTab.ALL) {
                item(key = "liked_hero", contentType = "hero") {
                    Box(
                        modifier = Modifier
                            .ariaEntrance(1)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary,
                                    ),
                                ),
                            )
                            .clickable {
                                if (likedSongs.isNotEmpty()) {
                                    onPlayTracks(likedSongs.map { it.toMediaMetadata() }, 0, false)
                                } else if (account.signedIn) {
                                    onOpenRemotePlaylist("LM")
                                }
                            }
                            .padding(20.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White.copy(alpha = 0.22f),
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Liked Music",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                                AriaRollingText(
                                    text = "${likedSongs.size} saved songs${if (account.signedIn) " · Synced" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                            if (likedSongs.isNotEmpty()) {
                                IconButton(
                                    onClick = { onPlayTracks(likedSongs.map { it.toMediaMetadata() }, 0, true) },
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.2f)),
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = Color.White)
                                }
                                Spacer(Modifier.width(8.dp))
                                IconButton(
                                    onClick = { onPlayTracks(likedSongs.map { it.toMediaMetadata() }, 0, false) },
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = Color.Black)
                                }
                            }
                        }
                    }
                }
            }

            // Liked songs list
            if (activeTab == LibraryTab.LIKED) {
                item(key = "sort_bar") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(LibrarySort.entries) { sort ->
                            val selected = sortMode == sort
                            Surface(
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                onClick = { sortMode = sort },
                            ) {
                                Text(
                                    sort.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
                if (sortedLiked.isEmpty()) {
                    item(key = "liked_empty", contentType = "empty") { EmptyLibraryHint("Songs you like appear here instantly.") }
                } else {
                    val likedMetas = sortedLiked.map { it.toMediaMetadata() }
                    itemsIndexed(
                        items = likedMetas,
                        key = { _, meta -> "liked_${meta.id}" },
                        contentType = { _, _ -> "track" },
                    ) { index, meta ->
                        SwipeableTrackRow(
                            track = meta,
                            isCurrent = meta.id == currentTrackId,
                            isPlaying = isPlaying && meta.id == currentTrackId,
                            isLiked = meta.id in likedIds,
                            isCached = meta.id in cachedIds,
                            swipeEnabled = swipeEnabled,
                            onClick = { onPlayTracks(likedMetas, index, false) },
                            onSwipePlayNext = { onSwipePlayNext(meta) },
                            onSwipeToggleLike = { onSwipeToggleLike(meta) },
                            onMoreClick = { onTrackMore(meta) },
                            modifier = Modifier.animateItem().padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            // Local + Remote Playlists (with tag filtering #19)
            if (activeTab == LibraryTab.ALL || activeTab == LibraryTab.PLAYLISTS) {
                if (playlists.isNotEmpty()) {
                    item { ExpressiveSectionHeader(title = "Your playlists") }
                    if (distinctTags.isNotEmpty()) {
                        item(key = "pl_tag_chips") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(listOf("All") + distinctTags) { tag ->
                                    val sel = selectedTag.equals(tag, ignoreCase = true)
                                    Surface(
                                        shape = if (sel) RoundedCornerShape(10.dp) else CircleShape,
                                        color = if (sel) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                        onClick = { selectedTag = tag },
                                    ) {
                                        Text(tag, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp))
                                    }
                                }
                            }
                        }
                    }
                    items(visiblePlaylists, key = { "pl_${it.playlist.id}" }) { pw ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenLocalPlaylist(pw.playlist.id) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!pw.playlist.thumbnailUrl.isNullOrBlank()) {
                                    ArtImage(pw.playlist.thumbnailUrl, pw.playlist.name, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pw.playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${pw.songCount} tracks · Local", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (pw.playlist.tag.isNotBlank()) {
                                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
                                            Text(
                                                pw.playlist.tag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (remotePlaylists.isNotEmpty()) {
                    item { ExpressiveSectionHeader(title = "YouTube Music playlists") }
                    items(remotePlaylists, key = { "rpl_${it.id}" }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenRemotePlaylist(pl.id) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtImage(
                                url = pl.thumbnail.highResThumbnail(544),
                                contentDescription = pl.title,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(54.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(pl.songCountText, pl.author?.name).joinToString(" · ").ifBlank { "YouTube Music" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (activeTab == LibraryTab.PLAYLISTS && playlists.isEmpty() && remotePlaylists.isEmpty()) {
                    item { EmptyLibraryHint("Tap \"New playlist\" to build your first collection.") }
                }
            }

            // Saved Albums
            if (activeTab == LibraryTab.ALL || activeTab == LibraryTab.ALBUMS) {
                if (savedAlbums.isNotEmpty()) {
                    item { ExpressiveSectionHeader(title = "Saved albums") }
                    items(savedAlbums, key = { "alb_${it.id}" }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenAlbum(album.id) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtImage(album.thumbnailUrl, album.title, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(54.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(album.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(album.artistName, album.year?.toString()).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (activeTab == LibraryTab.ALBUMS) {
                    item { EmptyLibraryHint("Save albums while exploring to keep them close.") }
                }
            }

            // Followed Artists
            if (activeTab == LibraryTab.ALL || activeTab == LibraryTab.ARTISTS) {
                if (followedArtists.isNotEmpty()) {
                    item { ExpressiveSectionHeader(title = "Followed artists") }
                    items(followedArtists, key = { "art_${it.id}" }) { artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenArtist(artist.id) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ArtImage(artist.thumbnailUrl, artist.name, shape = RoundedCornerShape(percent = 50), modifier = Modifier.size(54.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(artist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else if (activeTab == LibraryTab.ARTISTS) {
                    item { EmptyLibraryHint("Follow artists to find them quickly here.") }
                }
            }

            // Local device audio library (Mornye & Sora inspired)
            if (activeTab == LibraryTab.LOCAL) {
                item(key = "local_header", contentType = "header") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Device audio files", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (localTracks.isEmpty()) "Play local MP3, FLAC, M4A & OGG with Rust DSP"
                                    else "${localTracks.size} tracks found on device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (localScanning) {
                                LoadingIndicator(modifier = Modifier.size(24.dp))
                            } else {
                                FilledTonalButton(onClick = { requestOrScanLocal() }, shape = CircleShape) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (localTracks.isEmpty()) "Scan" else "Rescan")
                                }
                            }
                        }
                    }
                }
                if (localTracks.isNotEmpty()) {
                    itemsIndexed(
                        items = localTracks,
                        key = { _, t -> "loc_${t.id}" },
                        contentType = { _, _ -> "track" },
                    ) { idx, meta ->
                        SwipeableTrackRow(
                            track = meta,
                            isCurrent = meta.id == currentTrackId,
                            isPlaying = isPlaying && meta.id == currentTrackId,
                            isLiked = meta.id in likedIds,
                            isCached = true,
                            swipeEnabled = swipeEnabled,
                            onClick = { onPlayTracks(localTracks, idx, false) },
                            onSwipePlayNext = { onSwipePlayNext(meta) },
                            onSwipeToggleLike = { onSwipeToggleLike(meta) },
                            onMoreClick = { onTrackMore(meta) },
                            modifier = Modifier.animateItem().padding(horizontal = 4.dp),
                        )
                    }
                } else if (permPermanentlyDenied) {
                    item(key = "local_denied", contentType = "empty") {
                        EmptyLibraryHint("Audio permission was denied. Tap Scan above to open App Settings and enable it.")
                    }
                }
            }

            // History
            if (activeTab == LibraryTab.HISTORY) {
                if (history.isEmpty()) {
                    item { EmptyLibraryHint("Your listening history will appear as you play music.") }
                } else {
                    items(history, key = { "hist_${it.id}" }) { event ->
                        val meta = MediaMetadata(
                            id = event.songId,
                            title = event.title,
                            artists = listOf(MediaMetadata.Artist(event.artistId, event.artistName)),
                            thumbnailUrl = event.thumbnailUrl,
                            album = event.albumId?.let { MediaMetadata.Album(it, event.albumTitle.orEmpty()) },
                        )
                        TrackRow(
                            track = meta,
                            isCurrent = meta.id == currentTrackId,
                            isPlaying = isPlaying && meta.id == currentTrackId,
                            onClick = { onPlayTracks(listOf(meta), 0, false) },
                            onMoreClick = { onTrackMore(meta) },
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            if (activeTab == LibraryTab.ALL && likedSongs.isEmpty() && playlists.isEmpty() && remotePlaylists.isEmpty() && savedAlbums.isEmpty() && followedArtists.isEmpty()) {
                item {
                    EmptyLibraryHint("Start exploring on Home or Search — every song you like, save, or play is collected right here.")
                }
            }
        }
    }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null) },
            title = { Text("Create playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onCreatePlaylist(name, desc)
                        showCreateDialog = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showPermRationale) {
        AlertDialog(
            onDismissRequest = { showPermRationale = false },
            icon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
            title = { Text("Access local music?") },
            text = { Text("Aria needs audio library access to find and play music files stored on your device. No files leave your phone.") },
            confirmButton = {
                Button(onClick = {
                    showPermRationale = false
                    permissionLauncher.launch(audioPermission)
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showPermRationale = false }) { Text("Not now") }
            },
        )
    }

    if (showImportDialog) {
        var url by remember { mutableStateOf("") }
        var importing by remember { mutableStateOf(false) }
        var statusText by remember { mutableStateOf<String?>(null) }
        var errorText by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!importing) showImportDialog = false },
            title = { Text("Import Playlist URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Paste a public link from YouTube Music, Spotify, Deezer, Apple Music, Tidal, or Qobuz. Tracks are matched onto YouTube Music.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it; errorText = null },
                        placeholder = { Text("https://open.spotify.com/playlist/...") },
                        singleLine = true,
                        enabled = !importing,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (importing) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(statusText ?: "Importing…", style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    errorText?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(
                    enabled = !importing && url.isNotBlank(),
                    onClick = {
                        importing = true
                        errorText = null
                        statusText = "Starting import…"
                        scope.launch {
                            onImportPlaylistUrl(url.trim()) { p -> statusText = p }
                                .onSuccess {
                                    importing = false
                                    showImportDialog = false
                                }
                                .onFailure { err ->
                                    importing = false
                                    errorText = err.message ?: "Import failed"
                                }
                        }
                    },
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(enabled = !importing, onClick = { showImportDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun EmptyLibraryHint(text: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            Icons.Rounded.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(36.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
