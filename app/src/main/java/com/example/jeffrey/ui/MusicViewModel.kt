package com.example.jeffrey.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.jeffrey.JeffreyApp
import com.example.jeffrey.data.EmbeddedLyrics
import com.example.jeffrey.data.EmbeddedLyricsReader
import com.example.jeffrey.data.model.Album
import com.example.jeffrey.data.model.Artist
import com.example.jeffrey.data.model.LibraryTab
import com.example.jeffrey.data.model.Playlist
import com.example.jeffrey.data.model.Song
import com.example.jeffrey.data.model.SortOption
import com.example.jeffrey.data.settings.ColorFidelity
import com.example.jeffrey.data.settings.ColorSource
import com.example.jeffrey.data.settings.EqBandCount
import com.example.jeffrey.data.settings.EqPreset
import com.example.jeffrey.data.settings.HapticIntensity
import com.example.jeffrey.data.settings.ListDensity
import com.example.jeffrey.data.settings.MotionPreset
import com.example.jeffrey.data.settings.PlaybarStyle
import com.example.jeffrey.data.settings.ThemeMode
import com.example.jeffrey.data.settings.UserSettings
import com.example.jeffrey.playback.AudioDiagnosticsResolver
import com.example.jeffrey.playback.AudioEffectsCapabilities
import com.example.jeffrey.playback.AudioSignalChainInfo
import com.example.jeffrey.playback.AudioVisualizerAnalyzer
import com.example.jeffrey.playback.PlaybackState
import com.example.jeffrey.playback.VisualizerFrame
import com.example.jeffrey.ui.theme.AlbumArtPalette
import com.example.jeffrey.ui.theme.extractAlbumArtPalette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val totalSongs: Int = 0,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.TITLE,
    val isScanning: Boolean = false,
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as JeffreyApp
    private val musicRepository = app.musicRepository
    private val settingsRepository = app.settingsRepository
    private val audioEffectsEngine = app.audioEffectsEngine
    private val playbackManager = app.playbackManager

    private val _searchQuery = MutableStateFlow("")
    private val _sortOption = MutableStateFlow(SortOption.TITLE)
    private val _isScanning = MutableStateFlow(false)
    private val _albumArtPalette = MutableStateFlow<AlbumArtPalette?>(null)
    private val _currentLyrics = MutableStateFlow<EmbeddedLyrics>(EmbeddedLyrics.Empty)
    private val visualizerAnalyzer = AudioVisualizerAnalyzer(audioEffectsEngine.visualizerProcessor)
    private val _visualizerFrame = MutableStateFlow(VisualizerFrame())

    val albumArtPalette: StateFlow<AlbumArtPalette?> = _albumArtPalette.asStateFlow()
    val currentLyrics: StateFlow<EmbeddedLyrics> = _currentLyrics.asStateFlow()
    val visualizerFrame: StateFlow<VisualizerFrame> = _visualizerFrame.asStateFlow()

    fun stepVisualizerFrame(dtSec: Float) {
        val s = settings.value
        val playing = playbackState.value.isPlaying
        _visualizerFrame.value = visualizerAnalyzer.stepFrame(
            isPlaying = playing && s.animationsEnabled,
            dtSec = dtSec,
            sensitivity = s.visualizerSensitivity,
            decaySpeed = s.visualizerDecaySpeed,
        )
    }

    val playbackState: StateFlow<PlaybackState> = playbackManager.state

    val audioEffectsCapabilities: StateFlow<AudioEffectsCapabilities> = audioEffectsEngine.capabilities

    val settings: StateFlow<UserSettings> = settingsRepository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserSettings(),
        )

    val resolvedEqBandLevelsDb: StateFlow<List<Float>> = settings
        .map { userSettings -> audioEffectsEngine.resolveBandLevels(userSettings) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = List(EqBandCount.BANDS_10.count) { 0f },
        )

    val signalChainInfo: StateFlow<AudioSignalChainInfo> = combine(
        playbackState,
        audioEffectsEngine.liveFormat,
        settings,
        audioEffectsCapabilities,
    ) { playback, liveFmt, userSettings, caps ->
        AudioDiagnosticsResolver.buildSignalChain(
            context = app,
            song = playback.currentSong,
            liveFormat = liveFmt,
            settings = userSettings,
            capabilities = caps,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AudioDiagnosticsResolver.buildSignalChain(
            context = app,
            song = null,
            liveFormat = audioEffectsEngine.liveFormat.value,
            settings = UserSettings(),
            capabilities = AudioEffectsCapabilities(),
        ),
    )

    val libraryState: StateFlow<LibraryUiState> = combine(
        musicRepository.songs,
        musicRepository.playlists,
        _searchQuery,
        _sortOption,
        _isScanning,
    ) { allSongs, playlists, query, sort, scanning ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            allSongs
        } else {
            allSongs.filter { song ->
                song.title.contains(trimmed, ignoreCase = true) ||
                    song.artist.contains(trimmed, ignoreCase = true) ||
                    song.album.contains(trimmed, ignoreCase = true)
            }
        }

        val sortedSongs = when (sort) {
            SortOption.TITLE -> filtered.sortedBy { it.title.lowercase() }
            SortOption.ARTIST -> filtered.sortedWith(
                compareBy<Song> { it.artist.lowercase() }.thenBy { it.title.lowercase() },
            )
            SortOption.DURATION -> filtered.sortedByDescending { it.durationMs }
            SortOption.DATE_ADDED -> filtered.sortedByDescending { it.dateAddedSec }
        }

        val albums = filtered
            .groupBy { it.albumId }
            .values
            .map { group ->
                val first = group.first()
                Album(
                    id = first.albumId,
                    name = first.album,
                    artist = first.artist,
                    albumArtUri = first.albumArtUri,
                    songCount = group.size,
                    totalDurationMs = group.sumOf { it.durationMs },
                )
            }
            .sortedBy { it.name.lowercase() }

        val artists = filtered
            .groupBy { it.artist }
            .map { (name, group) ->
                Artist(
                    name = name,
                    songCount = group.size,
                    albumCount = group.map { it.albumId }.distinct().size,
                    sampleArtUri = group.firstOrNull()?.albumArtUri,
                )
            }
            .sortedBy { it.name.lowercase() }

        val filteredPlaylists = if (trimmed.isEmpty()) {
            playlists
        } else {
            playlists.filter { it.name.contains(trimmed, ignoreCase = true) }
        }

        LibraryUiState(
            songs = sortedSongs,
            albums = albums,
            artists = artists,
            playlists = filteredPlaylists,
            totalSongs = allSongs.size,
            searchQuery = query,
            sortOption = sort,
            isScanning = scanning,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    init {
        playbackManager.connect()

        // Keep PlaybackManager song metadata index updated
        viewModelScope.launch {
            musicRepository.songs.collect { songs ->
                playbackManager.updateLibraryIndex(songs)
            }
        }

        // Extract full-res embedded album art palette & embedded lyrics whenever current track changes
        viewModelScope.launch {
            playbackState
                .map { it.currentSong?.let { s -> s.contentUri to s.albumArtUri } }
                .distinctUntilChanged()
                .collect { pair ->
                    if (pair == null) {
                        _albumArtPalette.value = null
                        _currentLyrics.value = EmbeddedLyrics.Empty
                    } else {
                        val (contentUri, fallbackArtUri) = pair
                        launch {
                            _albumArtPalette.value = extractAlbumArtPalette(app, contentUri, fallbackArtUri)
                        }
                        launch {
                            _currentLyrics.value = EmbeddedLyricsReader.readLyrics(app, contentUri)
                        }
                    }
                }
        }
    }

    fun scanLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            runCatching { musicRepository.syncLibrary() }
            _isScanning.value = false
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun onSortOptionChange(option: SortOption) {
        _sortOption.value = option
    }

    // Playback actions
    fun playSongs(songs: List<Song>, startIndex: Int = 0) = playbackManager.playSongs(songs, startIndex)
    fun shuffleSongs(songs: List<Song>) = playbackManager.playShuffled(songs)
    fun togglePlayPause() = playbackManager.togglePlayPause()
    fun skipNext() = playbackManager.skipNext()
    fun skipPrevious() = playbackManager.skipPrevious()
    fun seekToFraction(fraction: Float) = playbackManager.seekToFraction(fraction)
    fun seekToMs(positionMs: Long) = playbackManager.seekTo(positionMs)
    fun toggleShuffle() = playbackManager.toggleShuffle()
    fun cycleRepeatMode() = playbackManager.cycleRepeatMode()

    // Playlist actions
    fun createPlaylist(name: String) {
        viewModelScope.launch { musicRepository.createPlaylist(name) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { musicRepository.deletePlaylist(playlistId) }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { musicRepository.addSongToPlaylist(playlistId, songId) }
    }

    fun createPlaylistAndAddSong(name: String, songId: Long) {
        viewModelScope.launch {
            val id = musicRepository.createPlaylist(name)
            if (id > 0L) {
                musicRepository.addSongToPlaylist(id, songId)
            }
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { musicRepository.removeSongFromPlaylist(playlistId, songId) }
    }

    fun toggleFavoriteSong(songId: Long) {
        viewModelScope.launch { settingsRepository.toggleFavoriteSong(songId) }
    }

    // Theme, Layout & UI Settings actions
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setColorSource(source: ColorSource) {
        viewModelScope.launch { settingsRepository.setColorSource(source) }
    }

    fun setColorFidelity(fidelity: ColorFidelity) {
        viewModelScope.launch { settingsRepository.setColorFidelity(fidelity) }
    }

    fun setCustomSeedColor(argb: Long) {
        viewModelScope.launch { settingsRepository.setCustomSeedColor(argb) }
    }

    fun setAdaptationIntensity(intensity: Float) {
        viewModelScope.launch { settingsRepository.setAdaptationIntensity(intensity) }
    }

    fun setAlbumArtGlowEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAlbumArtGlowEnabled(enabled) }
    }

    fun setNowPlayingFullScreen(fullScreen: Boolean) {
        viewModelScope.launch { settingsRepository.setNowPlayingFullScreen(fullScreen) }
    }

    fun setPlaybarStyle(style: PlaybarStyle) {
        viewModelScope.launch { settingsRepository.setPlaybarStyle(style) }
    }

    fun setPlaybarThickness(thicknessDp: Float) {
        viewModelScope.launch { settingsRepository.setPlaybarThickness(thicknessDp) }
    }

    fun setPlaybarGlowEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPlaybarGlowEnabled(enabled) }
    }

    fun setVisualizerSensitivity(sensitivity: Float) {
        viewModelScope.launch { settingsRepository.setVisualizerSensitivity(sensitivity) }
    }

    fun setVisualizerDecaySpeed(decaySpeed: Float) {
        viewModelScope.launch { settingsRepository.setVisualizerDecaySpeed(decaySpeed) }
    }

    fun setVisualizerPeakHoldCaps(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setVisualizerPeakHoldCaps(enabled) }
    }

    fun setWavySeekbarEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setWavySeekbarEnabled(enabled) }
    }

    fun setWaveAmplitude(amplitude: Float) {
        viewModelScope.launch { settingsRepository.setWaveAmplitude(amplitude) }
    }

    fun setWaveSpeed(speed: Float) {
        viewModelScope.launch { settingsRepository.setWaveSpeed(speed) }
    }

    fun setAlbumArtCornerRadius(radiusDp: Int) {
        viewModelScope.launch { settingsRepository.setAlbumArtCornerRadius(radiusDp) }
    }

    fun setCircularSpinningArt(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCircularSpinningArt(enabled) }
    }

    fun setShowAudioFormatBadge(show: Boolean) {
        viewModelScope.launch { settingsRepository.setShowAudioFormatBadge(show) }
    }

    fun toggleTabVisibility(tab: LibraryTab) {
        viewModelScope.launch { settingsRepository.toggleTabVisibility(tab) }
    }

    fun setListDensity(density: ListDensity) {
        viewModelScope.launch { settingsRepository.setListDensity(density) }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { settingsRepository.setFontScale(scale) }
    }

    // Haptics & Motion
    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAnimationsEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun setHapticIntensity(intensity: HapticIntensity) {
        viewModelScope.launch { settingsRepository.setHapticIntensity(intensity) }
    }

    fun setMotionPreset(preset: MotionPreset) {
        viewModelScope.launch { settingsRepository.setMotionPreset(preset) }
    }

    // Bit-Perfect, Equalizer & Stereo Widening actions
    fun setBitPerfectMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBitPerfectMode(enabled) }
    }

    fun setEqEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEqEnabled(enabled) }
    }

    fun setEqBandCount(bandCount: EqBandCount) {
        val currentPreset = settings.value.eqPreset
        val mappedLevels = if (currentPreset == EqPreset.CUSTOM) {
            List(bandCount.count) { 0f }
        } else {
            audioEffectsEngine.presetLevelsDb(currentPreset, bandCount)
        }
        viewModelScope.launch {
            settingsRepository.setEqBandCount(bandCount, mappedLevels)
        }
    }

    fun selectEqPreset(preset: EqPreset) {
        val bandCount = settings.value.eqBandCount
        val levels = if (preset == EqPreset.CUSTOM) {
            resolvedEqBandLevelsDb.value
        } else {
            audioEffectsEngine.presetLevelsDb(preset, bandCount)
        }
        viewModelScope.launch {
            settingsRepository.setEqPresetAndBands(preset, levels)
        }
    }

    fun setEqBandLevel(bandIndex: Int, levelDb: Float) {
        val current = resolvedEqBandLevelsDb.value.toMutableList()
        if (bandIndex !in current.indices) return
        current[bandIndex] = levelDb.coerceIn(-12f, 12f)
        viewModelScope.launch {
            settingsRepository.setEqPresetAndBands(EqPreset.CUSTOM, current)
        }
    }

    fun setEqPreampDb(preampDb: Float) {
        viewModelScope.launch { settingsRepository.setEqPreampDb(preampDb) }
    }

    fun setEqAutoPreampLimiter(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEqAutoPreampLimiter(enabled) }
    }

    fun setBassBoostStrength(strength: Int) {
        viewModelScope.launch { settingsRepository.setBassBoostStrength(strength) }
    }

    fun setStereoWideningEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setStereoWideningEnabled(enabled) }
    }

    fun setStereoWidth(width: Float) {
        viewModelScope.launch { settingsRepository.setStereoWidth(width) }
    }
}
