package com.example.jeffrey

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.jeffrey.data.model.LibraryTab
import com.example.jeffrey.data.model.Song
import com.example.jeffrey.ui.MusicViewModel
import com.example.jeffrey.ui.components.MiniPlayerBar
import com.example.jeffrey.ui.haptics.LocalHaptics
import com.example.jeffrey.ui.haptics.rememberHapticsManager
import com.example.jeffrey.ui.motion.LocalMotionTokens
import com.example.jeffrey.ui.motion.MotionTokens
import com.example.jeffrey.ui.screens.AddToPlaylistDialog
import com.example.jeffrey.ui.screens.EqualizerScreen
import com.example.jeffrey.ui.screens.LibraryScreen
import com.example.jeffrey.ui.screens.NowPlayingScreen
import com.example.jeffrey.ui.screens.SettingsScreen
import com.example.jeffrey.ui.screens.SongRowItem
import com.example.jeffrey.ui.theme.JeffreyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JeffreyRootApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JeffreyRootApp(
    viewModel: MusicViewModel = viewModel(),
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val albumArtPalette by viewModel.albumArtPalette.collectAsStateWithLifecycle()
    val currentLyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val signalChainInfo by viewModel.signalChainInfo.collectAsStateWithLifecycle()
    val visualizerFrame by viewModel.visualizerFrame.collectAsStateWithLifecycle()
    val eqCapabilities by viewModel.audioEffectsCapabilities.collectAsStateWithLifecycle()
    val resolvedEqBandsDb by viewModel.resolvedEqBandLevelsDb.collectAsStateWithLifecycle()

    val hapticsManager = rememberHapticsManager(
        enabled = settings.hapticsEnabled,
        intensity = settings.hapticIntensity,
    )
    val motionTokens = remember(settings.motionPreset, settings.animationsEnabled) {
        MotionTokens(
            preset = settings.motionPreset,
            animationsEnabled = settings.animationsEnabled,
        )
    }

    // Sync real-time 60/120fps FFT audio visualizer analyzer to Compose frame clock
    val visualizerActive = settings.animationsEnabled &&
        (playbackState.isPlaying || visualizerFrame.rms > 0f || visualizerFrame.beatImpulse > 0f)
    LaunchedEffect(visualizerActive) {
        if (!visualizerActive) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
            lastNanos = now
            viewModel.stepVisualizerFrame(dtSec)
        }
    }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results[audioPermission] == true
        hasAudioPermission = granted
        if (granted) {
            viewModel.scanLibrary()
        }
    }

    val requestPermissions = {
        val toRequest = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(toRequest)
    }

    LaunchedEffect(hasAudioPermission) {
        if (hasAudioPermission) {
            viewModel.scanLibrary()
        } else {
            requestPermissions()
        }
    }

    val visibleTabs = remember(settings.visibleTabs) {
        LibraryTab.entries.filter { it in settings.visibleTabs }.ifEmpty { listOf(LibraryTab.SONGS) }
    }
    var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.SONGS) }
    if (selectedTab !in visibleTabs) {
        selectedTab = visibleTabs.first()
    }

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var songForPlaylistDialog by remember { mutableStateOf<Song?>(null) }

    BackHandler(enabled = showEqualizer || showNowPlaying || showSettings) {
        when {
            showEqualizer -> showEqualizer = false
            showNowPlaying -> showNowPlaying = false
            showSettings -> showSettings = false
        }
    }

    CompositionLocalProvider(
        LocalHaptics provides hapticsManager,
        LocalMotionTokens provides motionTokens,
    ) {
        JeffreyTheme(
            settings = settings,
            albumArtPalette = albumArtPalette,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.surface,
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = playbackState.currentSong != null,
                                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                            ) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onOpenNowPlaying = { showNowPlaying = true },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                )
                            }

                            if (visibleTabs.size > 1) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    tonalElevation = 0.dp,
                                ) {
                                    visibleTabs.forEach { tab ->
                                        val selected = tab == selectedTab
                                        val icon = when (tab) {
                                            LibraryTab.SONGS -> Icons.Rounded.MusicNote
                                            LibraryTab.ALBUMS -> Icons.Rounded.Album
                                            LibraryTab.ARTISTS -> Icons.Rounded.Person
                                            LibraryTab.PLAYLISTS -> Icons.AutoMirrored.Rounded.PlaylistPlay
                                        }
                                        val iconScale by animateFloatAsState(
                                            targetValue = if (selected) 1.15f else 1.0f,
                                            animationSpec = motionTokens.bouncySpring(),
                                            label = "navIconScale",
                                        )
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                if (!selected) {
                                                    hapticsManager.microTick()
                                                    selectedTab = tab
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = tab.label,
                                                    modifier = Modifier.scale(iconScale),
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding()),
                    ) {
                        LibraryScreen(
                            selectedTab = selectedTab,
                            songs = libraryState.songs,
                            albums = libraryState.albums,
                            artists = libraryState.artists,
                            playlists = libraryState.playlists,
                            searchQuery = libraryState.searchQuery,
                            sortOption = libraryState.sortOption,
                            listDensity = settings.listDensity,
                            currentSongId = playbackState.currentSong?.id,
                            isAudioPlaying = playbackState.isPlaying,
                            isScanning = libraryState.isScanning,
                            hasAudioPermission = hasAudioPermission,
                            onRequestPermission = requestPermissions,
                            onSearchQueryChange = viewModel::onSearchQueryChange,
                            onSortOptionChange = viewModel::onSortOptionChange,
                            onRescan = viewModel::scanLibrary,
                            onOpenSettings = {
                                hapticsManager.softTap()
                                showSettings = true
                            },
                            onPlaySongs = viewModel::playSongs,
                            onShuffleSongs = viewModel::shuffleSongs,
                            onAddToPlaylistClick = { songForPlaylistDialog = it },
                            onCreatePlaylist = viewModel::createPlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onRemoveSongFromPlaylist = viewModel::removeSongFromPlaylist,
                            bottomContentPadding = PaddingValues(
                                bottom = innerPadding.calculateBottomPadding() + 16.dp,
                            ),
                        )
                    }
                }

                // Settings Screen Overlay
                AnimatedVisibility(
                    visible = showSettings,
                    enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
                ) {
                    SettingsScreen(
                        settings = settings,
                        totalSongs = libraryState.totalSongs,
                        onBack = { showSettings = false },
                        onOpenEqualizer = { showEqualizer = true },
                        onToggleBitPerfect = viewModel::setBitPerfectMode,
                        onThemeModeChange = viewModel::setThemeMode,
                        onColorSourceChange = viewModel::setColorSource,
                        onColorFidelityChange = viewModel::setColorFidelity,
                        onSeedColorChange = viewModel::setCustomSeedColor,
                        onAdaptationIntensityChange = viewModel::setAdaptationIntensity,
                        onAlbumArtGlowToggle = viewModel::setAlbumArtGlowEnabled,
                        onPlaybarStyleChange = viewModel::setPlaybarStyle,
                        onPlaybarThicknessChange = viewModel::setPlaybarThickness,
                        onPlaybarGlowToggle = viewModel::setPlaybarGlowEnabled,
                        onVisualizerSensitivityChange = viewModel::setVisualizerSensitivity,
                        onVisualizerDecaySpeedChange = viewModel::setVisualizerDecaySpeed,
                        onVisualizerPeakHoldCapsToggle = viewModel::setVisualizerPeakHoldCaps,
                        onWavySeekbarToggle = viewModel::setWavySeekbarEnabled,
                        onWaveAmplitudeChange = viewModel::setWaveAmplitude,
                        onWaveSpeedChange = viewModel::setWaveSpeed,
                        onAlbumArtRadiusChange = viewModel::setAlbumArtCornerRadius,
                        onCircularSpinningToggle = viewModel::setCircularSpinningArt,
                        onShowFormatBadgeToggle = viewModel::setShowAudioFormatBadge,
                        onToggleTabVisibility = viewModel::toggleTabVisibility,
                        onListDensityChange = viewModel::setListDensity,
                        onFontScaleChange = viewModel::setFontScale,
                        onAnimationsEnabledToggle = viewModel::setAnimationsEnabled,
                        onHapticsEnabledToggle = viewModel::setHapticsEnabled,
                        onHapticIntensityChange = viewModel::setHapticIntensity,
                        onMotionPresetChange = viewModel::setMotionPreset,
                        onRescanLibrary = viewModel::scanLibrary,
                    )
                }

                // Full-screen Now Playing Overlay
                AnimatedVisibility(
                    visible = showNowPlaying,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                ) {
                    NowPlayingScreen(
                        playbackState = playbackState,
                        settings = settings,
                        albumArtPalette = albumArtPalette,
                        signalChainInfo = signalChainInfo,
                        visualizerFrame = visualizerFrame,
                        lyrics = currentLyrics,
                        onDismiss = { showNowPlaying = false },
                        onToggleFullScreenMode = viewModel::setNowPlayingFullScreen,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipNext,
                        onSkipPrevious = viewModel::skipPrevious,
                        onSeekFraction = viewModel::seekToFraction,
                        onSeekToMs = viewModel::seekToMs,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onToggleFavorite = viewModel::toggleFavoriteSong,
                        onAddToPlaylist = { songForPlaylistDialog = it },
                        onOpenQueue = { showQueueSheet = true },
                        onOpenEqualizer = { showEqualizer = true },
                    )
                }

                // Equalizer & Stereo Widening Overlay
                AnimatedVisibility(
                    visible = showEqualizer,
                    enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(),
                ) {
                    EqualizerScreen(
                        settings = settings,
                        capabilities = eqCapabilities,
                        resolvedBandLevelsDb = resolvedEqBandsDb,
                        onBack = { showEqualizer = false },
                        onToggleBitPerfect = viewModel::setBitPerfectMode,
                        onToggleEq = viewModel::setEqEnabled,
                        onSelectBandCount = viewModel::setEqBandCount,
                        onSelectPreset = viewModel::selectEqPreset,
                        onBandLevelChange = viewModel::setEqBandLevel,
                        onPreampChange = viewModel::setEqPreampDb,
                        onToggleAutoLimiter = viewModel::setEqAutoPreampLimiter,
                        onBassBoostChange = viewModel::setBassBoostStrength,
                        onToggleStereoWidening = viewModel::setStereoWideningEnabled,
                        onStereoWidthChange = viewModel::setStereoWidth,
                    )
                }

                // Up Next Queue Bottom Sheet
                if (showQueueSheet) {
                    ModalBottomSheet(
                        onDismissRequest = { showQueueSheet = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        ) {
                            Text(
                                text = "Up Next (${playbackState.queue.size})",
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            )
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 28.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(playbackState.queue, key = { idx, s -> "${s.id}_$idx" }) { idx, song ->
                                    SongRowItem(
                                        song = song,
                                        isCurrentSong = song.id == playbackState.currentSong?.id,
                                        isAudioPlaying = playbackState.isPlaying,
                                        density = settings.listDensity,
                                        onClick = {
                                            hapticsManager.softTap()
                                            viewModel.playSongs(playbackState.queue, idx)
                                            showQueueSheet = false
                                        },
                                        onAddToPlaylist = { songForPlaylistDialog = song },
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }

                // Add to Playlist Dialog
                songForPlaylistDialog?.let { targetSong ->
                    AddToPlaylistDialog(
                        song = targetSong,
                        playlists = libraryState.playlists,
                        onDismiss = { songForPlaylistDialog = null },
                        onSelectPlaylist = { playlistId ->
                            hapticsManager.softTap()
                            viewModel.addSongToPlaylist(playlistId, targetSong.id)
                            songForPlaylistDialog = null
                        },
                        onCreateAndAdd = { name ->
                            hapticsManager.softTap()
                            viewModel.createPlaylistAndAddSong(name, targetSong.id)
                            songForPlaylistDialog = null
                        },
                    )
                }
            }
        }
    }
}
