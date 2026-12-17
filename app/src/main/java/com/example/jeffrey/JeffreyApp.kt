package com.example.jeffrey

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.jeffrey.data.EmbeddedArtFetcher
import com.example.jeffrey.data.MediaStoreScanner
import com.example.jeffrey.data.MusicRepository
import com.example.jeffrey.data.SongArtKeyer
import com.example.jeffrey.data.local.JeffreyDatabase
import com.example.jeffrey.data.settings.SettingsRepository
import com.example.jeffrey.playback.AudioEffectsEngine
import com.example.jeffrey.playback.PlaybackManager

class JeffreyApp : Application(), ImageLoaderFactory {
    lateinit var database: JeffreyDatabase
        private set
    lateinit var musicRepository: MusicRepository
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var audioEffectsEngine: AudioEffectsEngine
        private set
    lateinit var playbackManager: PlaybackManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = JeffreyDatabase.getInstance(this)
        musicRepository = MusicRepository(
            musicDao = database.musicDao(),
            scanner = MediaStoreScanner(this),
        )
        settingsRepository = SettingsRepository(this)
        audioEffectsEngine = AudioEffectsEngine(this)
        playbackManager = PlaybackManager(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(SongArtKeyer())
                add(EmbeddedArtFetcher.Factory(this@JeffreyApp))
            }
            .crossfade(true)
            .build()
    }
}
