package com.example.jeffrey.data.model

import android.net.Uri
import java.util.Locale

enum class SortOption(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    DURATION("Duration"),
    DATE_ADDED("Date Added"),
}

enum class LibraryTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
}

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAddedSec: Long,
    val contentUri: String,
    val albumArtUri: String,
    val mimeType: String,
    val bitrateBps: Int,
    val sizeBytes: Long,
    val trackNumber: Int,
) {
    val parsedContentUri: Uri get() = Uri.parse(contentUri)
    val parsedAlbumArtUri: Uri get() = Uri.parse(albumArtUri)

    val formatLabel: String
        get() {
            val codec = when {
                mimeType.contains("flac", ignoreCase = true) -> "FLAC"
                mimeType.contains("wav", ignoreCase = true) -> "WAV"
                mimeType.contains("alac", ignoreCase = true) -> "ALAC"
                mimeType.contains("opus", ignoreCase = true) -> "OPUS"
                mimeType.contains("ogg", ignoreCase = true) || mimeType.contains("vorbis", ignoreCase = true) -> "OGG"
                mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) -> "AAC"
                mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "MP3"
                else -> mimeType.substringAfter('/').uppercase(Locale.US).ifBlank { "AUDIO" }
            }
            val kbps = if (bitrateBps > 0) {
                bitrateBps / 1000
            } else if (durationMs > 1000 && sizeBytes > 0) {
                ((sizeBytes * 8L) / durationMs).toInt()
            } else {
                0
            }
            return if (kbps > 0) "$codec • $kbps kbps" else codec
        }
}

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val albumArtUri: String,
    val songCount: Int,
    val totalDurationMs: Long,
)

data class Artist(
    val name: String,
    val songCount: Int,
    val albumCount: Int,
    val sampleArtUri: String?,
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val songs: List<Song>,
) {
    val songCount: Int get() = songs.size
    val coverArtUri: String? get() = songs.firstOrNull()?.albumArtUri
}

fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
