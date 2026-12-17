package com.example.jeffrey.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import okio.Buffer
import okio.source

/**
 * Request key that prioritizes full-resolution embedded picture bytes from [contentUri]
 * via MediaMetadataRetriever, falling back to [fallbackAlbumArtUri] only when absent.
 */
data class SongArtRequest(
    val contentUri: String?,
    val fallbackAlbumArtUri: String?,
)

class SongArtKeyer : Keyer<SongArtRequest> {
    override fun key(data: SongArtRequest, options: Options): String {
        return "embedded_art:${data.contentUri.orEmpty()}|${data.fallbackAlbumArtUri.orEmpty()}"
    }
}

class EmbeddedArtFetcher(
    private val context: Context,
    private val data: SongArtRequest,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        // 1. Try full-resolution embedded picture directly from the audio file
        val contentUriStr = data.contentUri
        if (!contentUriStr.isNullOrBlank()) {
            val embeddedBytes = extractEmbeddedPicture(contentUriStr)
            if (embeddedBytes != null && embeddedBytes.isNotEmpty()) {
                val buffer = Buffer().write(embeddedBytes)
                return SourceResult(
                    source = ImageSource(buffer, context),
                    mimeType = null,
                    dataSource = DataSource.DISK,
                )
            }
        }

        // 2. Fallback to MediaStore album art URI only if no embedded picture exists
        val fallbackStr = data.fallbackAlbumArtUri
        if (!fallbackStr.isNullOrBlank()) {
            val stream = runCatching {
                context.contentResolver.openInputStream(Uri.parse(fallbackStr))
            }.getOrNull()
            if (stream != null) {
                val buffer = Buffer()
                stream.use { input ->
                    buffer.writeAll(input.source())
                }
                if (buffer.size > 0L) {
                    return SourceResult(
                        source = ImageSource(buffer, context),
                        mimeType = null,
                        dataSource = DataSource.DISK,
                    )
                }
            }
        }

        return null
    }

    private fun extractEmbeddedPicture(uriString: String): ByteArray? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uriString))
            retriever.embeddedPicture
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<SongArtRequest> {
        override fun create(
            data: SongArtRequest,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = EmbeddedArtFetcher(context.applicationContext, data)
    }
}
