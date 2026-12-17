package com.example.jeffrey.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.jeffrey.data.model.Playlist
import com.example.jeffrey.data.model.Song

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: Long,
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
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId"), Index("songId")],
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val addedAtMs: Long = System.currentTimeMillis(),
)

data class PlaylistWithSongsEntity(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistSongCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "songId",
        ),
    )
    val songs: List<SongEntity>,
)

fun SongEntity.toDomain(): Song = Song(
    id = id,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    dateAddedSec = dateAddedSec,
    contentUri = contentUri,
    albumArtUri = albumArtUri,
    mimeType = mimeType,
    bitrateBps = bitrateBps,
    sizeBytes = sizeBytes,
    trackNumber = trackNumber,
)

fun Song.toEntity(): SongEntity = SongEntity(
    id = id,
    title = title,
    artist = artist,
    album = album,
    albumId = albumId,
    durationMs = durationMs,
    dateAddedSec = dateAddedSec,
    contentUri = contentUri,
    albumArtUri = albumArtUri,
    mimeType = mimeType,
    bitrateBps = bitrateBps,
    sizeBytes = sizeBytes,
    trackNumber = trackNumber,
)

fun PlaylistWithSongsEntity.toDomain(): Playlist = Playlist(
    id = playlist.id,
    name = playlist.name,
    createdAtMs = playlist.createdAtMs,
    songs = songs.map { it.toDomain() },
)
