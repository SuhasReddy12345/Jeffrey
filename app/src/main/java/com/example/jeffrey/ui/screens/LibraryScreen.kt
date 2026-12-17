package com.example.jeffrey.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.jeffrey.data.model.Album
import com.example.jeffrey.data.model.Artist
import com.example.jeffrey.data.model.LibraryTab
import com.example.jeffrey.data.model.Playlist
import com.example.jeffrey.data.model.Song
import com.example.jeffrey.data.model.SortOption
import com.example.jeffrey.data.model.formatDuration
import com.example.jeffrey.data.settings.ListDensity
import com.example.jeffrey.ui.components.AlbumArtImage
import com.example.jeffrey.ui.haptics.LocalHaptics
import com.example.jeffrey.ui.motion.AnimatedEqualizerBars
import com.example.jeffrey.ui.motion.pressScale
import kotlinx.coroutines.flow.distinctUntilChanged

data class CollectionDetail(
    val title: String,
    val subtitle: String,
    val artUri: String?,
    val songs: List<Song>,
    val playlistId: Long? = null,
)

@Composable
fun LibraryScreen(
    selectedTab: LibraryTab,
    songs: List<Song>,
    albums: List<Album>,
    artists: List<Artist>,
    playlists: List<Playlist>,
    searchQuery: String,
    sortOption: SortOption,
    listDensity: ListDensity,
    currentSongId: Long?,
    isAudioPlaying: Boolean,
    isScanning: Boolean,
    hasAudioPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (SortOption) -> Unit,
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveSongFromPlaylist: (Long, Long) -> Unit,
    bottomContentPadding: PaddingValues,
) {
    var activeDetail by remember { mutableStateOf<CollectionDetail?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    // Keep playlist detail in sync if songs are removed
    val resolvedDetail = activeDetail?.let { detail ->
        if (detail.playlistId != null) {
            val updated = playlists.firstOrNull { it.id == detail.playlistId }
            if (updated != null) {
                detail.copy(
                    title = updated.name,
                    subtitle = "${updated.songCount} tracks",
                    artUri = updated.coverArtUri,
                    songs = updated.songs,
                )
            } else {
                null
            }
        } else {
            detail
        }
    }

    if (resolvedDetail != null) {
        CollectionDetailView(
            detail = resolvedDetail,
            currentSongId = currentSongId,
            isAudioPlaying = isAudioPlaying,
            listDensity = listDensity,
            onBack = { activeDetail = null },
            onPlaySongs = onPlaySongs,
            onShuffleSongs = onShuffleSongs,
            onAddToPlaylistClick = onAddToPlaylistClick,
            onRemoveFromPlaylist = resolvedDetail.playlistId?.let { pid ->
                { songId -> onRemoveSongFromPlaylist(pid, songId) }
            },
            bottomContentPadding = bottomContentPadding,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Expressive Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "Jeffrey",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = when (selectedTab) {
                        LibraryTab.SONGS -> "${songs.size} tracks"
                        LibraryTab.ALBUMS -> "${albums.size} albums"
                        LibraryTab.ARTISTS -> "${artists.size} artists"
                        LibraryTab.PLAYLISTS -> "${playlists.size} playlists"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = onRescan,
                    shape = RoundedCornerShape(18.dp),
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Scan library",
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (!hasAudioPermission) {
            PermissionPromptCard(onGrantClick = onRequestPermission)
            return
        }

        // Expressive Search Bar
        val haptics = LocalHaptics.current
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused) haptics.microTick() },
            placeholder = {
                Text(
                    text = "Search songs, albums, artists...",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                )
            },
            trailingIcon = {
                AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Action bar (Sort + Shuffle All for Songs, New Playlist for Playlists)
        when (selectedTab) {
            LibraryTab.SONGS -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SortDropdownPill(
                        selectedSort = sortOption,
                        onSortSelected = onSortOptionChange,
                    )
                    FilledTonalButton(
                        onClick = { onShuffleSongs(songs) },
                        enabled = songs.isNotEmpty(),
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            LibraryTab.PLAYLISTS -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(
                        onClick = { showCreatePlaylistDialog = true },
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Playlist")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            else -> Unit
        }

        // Tab Content
        when (selectedTab) {
            LibraryTab.SONGS -> {
                if (songs.isEmpty()) {
                    EmptyLibraryState(
                        title = if (searchQuery.isNotBlank()) "No matching tracks" else "No local audio found",
                        subtitle = if (searchQuery.isNotBlank()) {
                            "Try a different search term"
                        } else {
                            "Add MP3, FLAC, or AAC files to your device and tap refresh"
                        },
                    )
                } else {
                    val songsListState = rememberLazyListState()
                    LaunchedEffect(songsListState) {
                        snapshotFlow { songsListState.firstVisibleItemIndex }
                            .distinctUntilChanged()
                            .collect { idx ->
                                if (idx > 0 && songsListState.isScrollInProgress) {
                                    haptics.scrollDetentTick()
                                }
                            }
                    }
                    LazyColumn(
                        state = songsListState,
                        contentPadding = bottomContentPadding,
                        verticalArrangement = Arrangement.spacedBy(if (listDensity == ListDensity.COMPACT) 4.dp else 8.dp),
                    ) {
                        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                            SongRowItem(
                                song = song,
                                isCurrentSong = song.id == currentSongId,
                                isAudioPlaying = isAudioPlaying,
                                density = listDensity,
                                onClick = {
                                    haptics.softTap()
                                    onPlaySongs(songs, index)
                                },
                                onAddToPlaylist = { onAddToPlaylistClick(song) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }

            LibraryTab.ALBUMS -> {
                if (albums.isEmpty()) {
                    EmptyLibraryState(
                        title = "No albums yet",
                        subtitle = "Albums appear automatically from your local audio library",
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = bottomContentPadding,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(albums, key = { it.id }) { album ->
                            AlbumCard(
                                album = album,
                                onClick = {
                                    val albumSongs = songs
                                        .filter { it.albumId == album.id }
                                        .sortedBy { it.trackNumber }
                                    activeDetail = CollectionDetail(
                                        title = album.name,
                                        subtitle = "${album.artist} • ${albumSongs.size} tracks",
                                        artUri = album.albumArtUri,
                                        songs = albumSongs,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            LibraryTab.ARTISTS -> {
                if (artists.isEmpty()) {
                    EmptyLibraryState(
                        title = "No artists yet",
                        subtitle = "Artists are grouped from your local music tracks",
                    )
                } else {
                    LazyColumn(
                        contentPadding = bottomContentPadding,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(artists, key = { it.name }) { artist ->
                            ArtistRowCard(
                                artist = artist,
                                onClick = {
                                    val artistSongs = songs.filter { it.artist.equals(artist.name, ignoreCase = true) }
                                    activeDetail = CollectionDetail(
                                        title = artist.name,
                                        subtitle = "${artist.albumCount} albums • ${artistSongs.size} tracks",
                                        artUri = artist.sampleArtUri,
                                        songs = artistSongs,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            LibraryTab.PLAYLISTS -> {
                if (playlists.isEmpty()) {
                    EmptyLibraryState(
                        title = "No playlists yet",
                        subtitle = "Create a playlist to organize your favorite offline tracks",
                    )
                } else {
                    LazyColumn(
                        contentPadding = bottomContentPadding,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(playlists, key = { it.id }) { playlist ->
                            PlaylistRowCard(
                                playlist = playlist,
                                onClick = {
                                    activeDetail = CollectionDetail(
                                        title = playlist.name,
                                        subtitle = "${playlist.songCount} tracks",
                                        artUri = playlist.coverArtUri,
                                        songs = playlist.songs,
                                        playlistId = playlist.id,
                                    )
                                },
                                onDelete = { onDeletePlaylist(playlist.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreatePlaylistDialog = false
            },
        )
    }
}

@Composable
private fun SortDropdownPill(
    selectedSort: SortOption,
    onSortSelected: (SortOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = "Sort by",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = selectedSort.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(20.dp),
        ) {
            SortOption.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    trailingIcon = {
                        if (option == selectedSort) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    onClick = {
                        onSortSelected(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRowItem(
    song: Song,
    isCurrentSong: Boolean,
    isAudioPlaying: Boolean = true,
    density: ListDensity,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    var menuExpanded by remember { mutableStateOf(false) }
    val artSize = if (density == ListDensity.COMPACT) 44.dp else 56.dp
    val verticalPad = if (density == ListDensity.COMPACT) 6.dp else 10.dp
    val shape = RoundedCornerShape(if (density == ListDensity.COMPACT) 18.dp else 24.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(0.97f)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.heavyThud()
                    onAddToPlaylist()
                },
            ),
        shape = shape,
        color = if (isCurrentSong) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = verticalPad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AlbumArtImage(
                artUri = song.albumArtUri,
                contentUri = song.contentUri,
                contentDescription = song.album,
                shape = RoundedCornerShape(if (density == ListDensity.COMPACT) 12.dp else 16.dp),
                modifier = Modifier.size(artSize),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = if (density == ListDensity.COMPACT) {
                        MaterialTheme.typography.titleSmall
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = if (isCurrentSong) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${song.artist} • ${formatDuration(song.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrentSong) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isCurrentSong) {
                AnimatedEqualizerBars(
                    isPlaying = isAudioPlaying,
                    barColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Track options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(20.dp),
                ) {
                    DropdownMenuItem(
                        text = { Text("Add to playlist") },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onAddToPlaylist()
                        },
                    )
                    if (onRemoveFromPlaylist != null) {
                        DropdownMenuItem(
                            text = { Text("Remove from playlist") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Delete, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onRemoveFromPlaylist()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumCard(
    album: Album,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            AlbumArtImage(
                artUri = album.albumArtUri,
                contentDescription = album.name,
                shape = RoundedCornerShape(20.dp),
                iconSize = 40.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${album.artist} • ${album.songCount}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ArtistRowCard(
    artist: Artist,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (artist.sampleArtUri != null) {
                AlbumArtImage(
                    artUri = artist.sampleArtUri,
                    contentDescription = artist.name,
                    shape = CircleShape,
                    modifier = Modifier.size(52.dp),
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.size(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${artist.albumCount} albums • ${artist.songCount} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlaylistRowCard(
    playlist: Playlist,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (playlist.coverArtUri != null) {
                AlbumArtImage(
                    artUri = playlist.coverArtUri,
                    contentDescription = playlist.name,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.size(56.dp),
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${playlist.songCount} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete playlist",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CollectionDetailView(
    detail: CollectionDetail,
    currentSongId: Long?,
    isAudioPlaying: Boolean,
    listDensity: ListDensity,
    onBack: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onAddToPlaylistClick: (Song) -> Unit,
    onRemoveFromPlaylist: ((Long) -> Unit)?,
    bottomContentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilledTonalIconButton(
                onClick = onBack,
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = detail.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = { onPlaySongs(detail.songs, 0) },
                enabled = detail.songs.isNotEmpty(),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Play All")
            }
            FilledTonalButton(
                onClick = { onShuffleSongs(detail.songs) },
                enabled = detail.songs.isNotEmpty(),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Shuffle")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (detail.songs.isEmpty()) {
            EmptyLibraryState(
                title = "Empty collection",
                subtitle = "Add tracks from your Songs tab to see them here",
            )
        } else {
            LazyColumn(
                contentPadding = bottomContentPadding,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(detail.songs, key = { _, song -> song.id }) { index, song ->
                    SongRowItem(
                        song = song,
                        isCurrentSong = song.id == currentSongId,
                        isAudioPlaying = isAudioPlaying,
                        density = listDensity,
                        onClick = { onPlaySongs(detail.songs, index) },
                        onAddToPlaylist = { onAddToPlaylistClick(song) },
                        onRemoveFromPlaylist = onRemoveFromPlaylist?.let { remove ->
                            { remove(song.id) }
                        },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionPromptCard(onGrantClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Access Your Local Music",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Jeffrey needs audio library permission to scan and play offline songs stored on your device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onGrantClick,
                shape = RoundedCornerShape(24.dp),
            ) {
                Text("Grant Audio Permission")
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Album,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("New Playlist", style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Playlist name") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(20.dp),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun AddToPlaylistDialog(
    song: Song,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onCreateAndAdd: (String) -> Unit,
) {
    var creatingNew by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Add to Playlist",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (creatingNew) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("New playlist name") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                    )
                } else {
                    if (playlists.isEmpty()) {
                        Text(
                            text = "No playlists yet. Create one below!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        playlists.forEach { playlist ->
                            Surface(
                                onClick = { onSelectPlaylist(playlist.id) },
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(playlist.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${playlist.songCount} tracks",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    TextButton(onClick = { creatingNew = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create new playlist")
                    }
                }
            }
        },
        confirmButton = {
            if (creatingNew) {
                Button(
                    onClick = { onCreateAndAdd(newName) },
                    enabled = newName.isNotBlank(),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Text("Create & Add")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
        },
        dismissButton = {
            if (creatingNew) {
                TextButton(onClick = { creatingNew = false }) {
                    Text("Back")
                }
            }
        },
    )
}
