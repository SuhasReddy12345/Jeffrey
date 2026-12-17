package com.example.jeffrey.data

import com.example.jeffrey.data.local.MusicDao
import com.example.jeffrey.data.local.PlaylistEntity
import com.example.jeffrey.data.local.PlaylistSongCrossRef
import com.example.jeffrey.data.local.toDomain
import com.example.jeffrey.data.local.toEntity
import com.example.jeffrey.data.model.Playlist
import com.example.jeffrey.data.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val musicDao: MusicDao,
    private val scanner: MediaStoreScanner,
) {
    val songs: Flow<List<Song>> = musicDao.observeAllSongs().map { list ->
        list.map { it.toDomain() }
    }

    val playlists: Flow<List<Playlist>> = musicDao.observePlaylistsWithSongs().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun syncLibrary(): Int {
        val scanned = scanner.scanAudioFiles()
        musicDao.replaceLibrary(scanned.map { it.toEntity() })
        return scanned.size
    }

    suspend fun createPlaylist(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        return musicDao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            musicDao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        musicDao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        musicDao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = songId))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        musicDao.removeSongFromPlaylist(playlistId, songId)
    }
}
