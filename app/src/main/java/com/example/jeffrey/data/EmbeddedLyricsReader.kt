package com.example.jeffrey.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

data class SyncedLyricLine(
    val timestampMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
)

sealed interface EmbeddedLyrics {
    data object Empty : EmbeddedLyrics
    data class Plain(val lines: List<String>) : EmbeddedLyrics
    data class Synced(val lines: List<SyncedLyricLine>) : EmbeddedLyrics
}

/**
 * Offline embedded lyrics reader supporting:
 * - ID3v2 USLT / SYLT frames (MP3 / WAV / AIFF)
 * - Vorbis comments LYRICS / UNSYNCEDLYRICS / SYNCEDLYRICS (FLAC / OGG / Opus)
 * - MP4 / M4A ©lyr atoms
 * - Both plain text and timestamped LRC ([mm:ss.xx] / [mm:ss.xxx]) parsing
 */
object EmbeddedLyricsReader {

    private val LRC_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TAG_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val SPEAKER_PREFIX_REGEX = Regex("""^\s*(?:v\d+|bg|vocals?|chorus|verse|agent\d*)\s*:\s*""", RegexOption.IGNORE_CASE)
    private val LRC_META_TAG_REGEX = Regex("""^\s*\[(?:ar|ti|al|by|offset|length|re|ve|au|lr):.*]\s*$""", RegexOption.IGNORE_CASE)

    suspend fun readLyrics(context: Context, contentUri: String): EmbeddedLyrics = withContext(Dispatchers.IO) {
        if (contentUri.isBlank()) return@withContext EmbeddedLyrics.Empty
        val uri = Uri.parse(contentUri)

        val rawResult = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(12)
                val headerRead = readFully(stream, header, 0, header.size)
                if (headerRead < 4) return@use null

                when {
                    // ID3v2 header ("ID3")
                    header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte() -> {
                        parseId3v2(header, stream)
                    }
                    // FLAC header ("fLaC")
                    header[0] == 'f'.code.toByte() && header[1] == 'L'.code.toByte() && header[2] == 'a'.code.toByte() && header[3] == 'C'.code.toByte() -> {
                        parseFlac(header, headerRead, stream)
                    }
                    // OGG / Opus ("OggS")
                    header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() && header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte() -> {
                        parseOgg(header, headerRead, stream)
                    }
                    // MP4 / M4A ("ftyp" at offset 4)
                    headerRead >= 8 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() && header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte() -> {
                        parseMp4(header, headerRead, stream)
                    }
                    else -> null
                }
            }
        }.getOrNull()

        when (rawResult) {
            is EmbeddedLyrics -> rawResult
            is String -> parseRawLyricsString(rawResult)
            else -> EmbeddedLyrics.Empty
        }
    }

    private fun parseRawLyricsString(raw: String): EmbeddedLyrics {
        val cleaned = raw.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (cleaned.isEmpty()) return EmbeddedLyrics.Empty

        val syncedLines = mutableListOf<SyncedLyricLine>()
        val rawLines = cleaned.split("\n")

        for (rawLine in rawLines) {
            if (LRC_META_TAG_REGEX.matches(rawLine)) continue
            val lineMatches = LRC_TAG_REGEX.findAll(rawLine).toList()
            if (lineMatches.isNotEmpty()) {
                val afterLineTags = rawLine.replace(LRC_TAG_REGEX, "")
                val withoutSpeaker = stripSpeakerPrefix(afterLineTags)
                val (cleanText, parsedWords) = parseEnhancedWords(withoutSpeaker)

                for (m in lineMatches) {
                    val totalMs = matchToMs(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                    if (cleanText.isNotEmpty()) {
                        syncedLines.add(
                            SyncedLyricLine(
                                timestampMs = totalMs,
                                text = cleanText,
                                words = parsedWords,
                            ),
                        )
                    }
                }
            } else if (WORD_TAG_REGEX.containsMatchIn(rawLine)) {
                // Line has only inline word timestamps (e.g. "v1: <00:38.169>Hello <00:38.500>world")
                val withoutSpeaker = stripSpeakerPrefix(rawLine)
                val (cleanText, parsedWords) = parseEnhancedWords(withoutSpeaker)
                val firstWordMs = parsedWords.firstOrNull()?.startMs
                if (cleanText.isNotEmpty() && firstWordMs != null) {
                    syncedLines.add(
                        SyncedLyricLine(
                            timestampMs = firstWordMs,
                            text = cleanText,
                            words = parsedWords,
                        ),
                    )
                }
            }
        }

        if (syncedLines.size >= 2) {
            return EmbeddedLyrics.Synced(syncedLines.sortedBy { it.timestampMs })
        }

        val plainLines = rawLines
            .filterNot { LRC_META_TAG_REGEX.matches(it) }
            .map { line ->
                stripSpeakerPrefix(line.replace(LRC_TAG_REGEX, ""))
                    .replace(WORD_TAG_REGEX, "")
                    .replace(Regex("""\s{2,}"""), " ")
                    .trim()
            }
        return if (plainLines.any { it.isNotEmpty() }) {
            EmbeddedLyrics.Plain(plainLines)
        } else {
            EmbeddedLyrics.Empty
        }
    }

    private fun stripSpeakerPrefix(input: String): String {
        var result = input.trimStart()
        // Strip repeated prefixes if any (e.g. "v1: bg: ...")
        while (true) {
            val next = result.replaceFirst(SPEAKER_PREFIX_REGEX, "")
            if (next == result) break
            result = next
        }
        return result
    }

    private fun parseEnhancedWords(lineBody: String): Pair<String, List<LyricWord>> {
        val wordMatches = WORD_TAG_REGEX.findAll(lineBody).toList()
        if (wordMatches.isEmpty()) {
            val clean = lineBody.replace(Regex("""\s{2,}"""), " ").trim()
            return clean to emptyList()
        }

        val rawSegments = mutableListOf<Pair<Long, String>>()
        for (i in wordMatches.indices) {
            val match = wordMatches[i]
            val startMs = matchToMs(match.groupValues[1], match.groupValues[2], match.groupValues[3])
            val segStart = match.range.last + 1
            val segEnd = if (i + 1 < wordMatches.size) wordMatches[i + 1].range.first else lineBody.length
            val segText = lineBody.substring(segStart, segEnd)
                .replace(SPEAKER_PREFIX_REGEX, "")
            if (segText.isNotBlank()) {
                rawSegments.add(startMs to segText)
            }
        }

        val words = rawSegments.mapIndexed { idx, (startMs, text) ->
            val endMs = rawSegments.getOrNull(idx + 1)?.first ?: (startMs + 800L)
            LyricWord(
                text = text,
                startMs = startMs,
                endMs = endMs.coerceAtLeast(startMs + 50L),
            )
        }

        val cleanText = lineBody
            .replace(WORD_TAG_REGEX, "")
            .let(::stripSpeakerPrefix)
            .replace(Regex("""\s{2,}"""), " ")
            .trim()

        return cleanText to words
    }

    private fun matchToMs(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val ms = when (fracStr.length) {
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            3 -> fracStr.toLongOrNull() ?: 0L
            else -> 0L
        }
        return min * 60_000L + sec * 1000L + ms
    }

    // --- ID3v2 (MP3 / WAV / AIFF) ---
    private fun parseId3v2(header12: ByteArray, stream: InputStream): Any? {
        val majorVersion = header12[3].toInt() and 0xFF
        val flags = header12[5].toInt() and 0xFF
        val tagSize = syncsafeInt(header12, 6).coerceAtMost(8 * 1024 * 1024)
        if (tagSize <= 0) return null

        // Already read 2 bytes of tag body in header12[10..11]
        val body = ByteArray(tagSize)
        val alreadyHave = minOf(2, tagSize)
        System.arraycopy(header12, 10, body, 0, alreadyHave)
        if (tagSize > alreadyHave) {
            readFully(stream, body, alreadyHave, tagSize - alreadyHave)
        }

        var pos = 0
        // Skip extended header if present
        if ((flags and 0x40) != 0 && pos + 4 <= body.size) {
            val extSize = if (majorVersion >= 4) syncsafeInt(body, pos) else bigEndianInt(body, pos)
            pos += if (majorVersion >= 4) extSize else extSize + 4
        }

        var usltText: String? = null
        var syltLines: List<SyncedLyricLine>? = null

        while (pos + 10 <= body.size) {
            val frameId = String(body, pos, 4, StandardCharsets.ISO_8859_1)
            if (frameId[0] == '\u0000') break
            val frameSize = if (majorVersion >= 4) {
                syncsafeInt(body, pos + 4)
            } else {
                bigEndianInt(body, pos + 4)
            }
            pos += 10
            if (frameSize <= 0 || pos + frameSize > body.size) break

            when (frameId) {
                "USLT" -> {
                    if (usltText == null) {
                        usltText = decodeUsltFrame(body, pos, frameSize)
                    }
                }
                "SYLT" -> {
                    if (syltLines == null) {
                        syltLines = decodeSyltFrame(body, pos, frameSize)
                    }
                }
            }
            pos += frameSize
        }

        if (!syltLines.isNullOrEmpty()) return EmbeddedLyrics.Synced(syltLines)
        return usltText
    }

    private fun decodeUsltFrame(data: ByteArray, offset: Int, length: Int): String? {
        if (length < 5) return null
        val encoding = data[offset].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val terminatorLen = if (encoding == 1 || encoding == 2) 2 else 1
        // Skip encoding(1) + language(3)
        var cursor = offset + 4
        val end = offset + length
        // Skip content descriptor up to null terminator
        cursor = skipNullTerminated(data, cursor, end, terminatorLen)
        if (cursor >= end) return null
        return decodeId3String(data, cursor, end - cursor, encoding, charset).trim().takeIf { it.isNotEmpty() }
    }

    private fun decodeSyltFrame(data: ByteArray, offset: Int, length: Int): List<SyncedLyricLine>? {
        if (length < 7) return null
        val encoding = data[offset].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val terminatorLen = if (encoding == 1 || encoding == 2) 2 else 1
        // encoding(1) + lang(3) + timeStampFormat(1) + contentType(1)
        val timeStampFormat = data[offset + 4].toInt() and 0xFF
        if (timeStampFormat != 2) return null // 2 = milliseconds

        var cursor = offset + 6
        val end = offset + length
        cursor = skipNullTerminated(data, cursor, end, terminatorLen)

        val result = mutableListOf<SyncedLyricLine>()
        while (cursor < end) {
            val textStart = cursor
            val next = skipNullTerminated(data, cursor, end, terminatorLen)
            val textLen = (next - terminatorLen - textStart).coerceAtLeast(0)
            if (next + 4 > end) break
            val text = decodeId3String(data, textStart, textLen, encoding, charset).trim()
            val timestampMs = bigEndianInt(data, next).toLong() and 0xFFFFFFFFL
            cursor = next + 4
            if (text.isNotEmpty()) {
                result.add(SyncedLyricLine(timestampMs, text))
            }
        }
        return result.takeIf { it.isNotEmpty() }?.sortedBy { it.timestampMs }
    }

    // --- FLAC (Vorbis Comment metadata block type 4) ---
    private fun parseFlac(header12: ByteArray, headerRead: Int, stream: InputStream): String? {
        // Re-wrap leftover bytes after "fLaC"
        val prefix = ByteArray((headerRead - 4).coerceAtLeast(0))
        if (prefix.isNotEmpty()) System.arraycopy(header12, 4, prefix, 0, prefix.size)
        val combined = PrefixInputStream(prefix, stream)

        val blockHeader = ByteArray(4)
        while (readFully(combined, blockHeader, 0, 4) == 4) {
            val isLast = (blockHeader[0].toInt() and 0x80) != 0
            val blockType = blockHeader[0].toInt() and 0x7F
            val blockLen = ((blockHeader[1].toInt() and 0xFF) shl 16) or
                ((blockHeader[2].toInt() and 0xFF) shl 8) or
                (blockHeader[3].toInt() and 0xFF)

            if (blockType == 4 && blockLen in 8..(4 * 1024 * 1024)) {
                val block = ByteArray(blockLen)
                if (readFully(combined, block, 0, blockLen) == blockLen) {
                    val found = parseVorbisCommentBlock(block, 0, blockLen)
                    if (found != null) return found
                }
                if (isLast) break
            } else {
                skipBytes(combined, blockLen.toLong())
                if (isLast) break
            }
        }
        return null
    }

    // --- OGG / Opus (scan first 256 KB for Vorbis/Opus comment headers) ---
    private fun parseOgg(header12: ByteArray, headerRead: Int, stream: InputStream): String? {
        val maxScan = 256 * 1024
        val buf = ByteArrayOutputStream()
        buf.write(header12, 0, headerRead)
        val chunk = ByteArray(8192)
        while (buf.size() < maxScan) {
            val r = stream.read(chunk)
            if (r <= 0) break
            buf.write(chunk, 0, minOf(r, maxScan - buf.size()))
        }
        val bytes = buf.toByteArray()

        // Locate "OpusTags" or Vorbis comment header (\x03vorbis)
        val opusIdx = indexOfAscii(bytes, "OpusTags")
        if (opusIdx >= 0) {
            return parseVorbisCommentBlock(bytes, opusIdx + 8, bytes.size - (opusIdx + 8))
        }
        val vorbisIdx = indexOfBytes(bytes, byteArrayOf(3, 'v'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'b'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte()))
        if (vorbisIdx >= 0) {
            return parseVorbisCommentBlock(bytes, vorbisIdx + 7, bytes.size - (vorbisIdx + 7))
        }
        return null
    }

    private fun parseVorbisCommentBlock(data: ByteArray, offset: Int, length: Int): String? {
        val end = offset + length
        if (offset + 8 > end) return null
        val bb = ByteBuffer.wrap(data, offset, length).order(ByteOrder.LITTLE_ENDIAN)
        val vendorLen = bb.int
        if (vendorLen < 0 || bb.remaining() < vendorLen + 4) return null
        bb.position(bb.position() + vendorLen)
        val commentCount = bb.int
        if (commentCount <= 0 || commentCount > 2048) return null

        var synced: String? = null
        var unsynced: String? = null
        for (i in 0 until commentCount) {
            if (bb.remaining() < 4) break
            val len = bb.int
            if (len < 0 || bb.remaining() < len) break
            val commentBytes = ByteArray(len)
            bb.get(commentBytes)
            val comment = String(commentBytes, StandardCharsets.UTF_8)
            val eqIdx = comment.indexOf('=')
            if (eqIdx > 0) {
                val key = comment.substring(0, eqIdx).uppercase()
                val value = comment.substring(eqIdx + 1)
                when (key) {
                    "SYNCEDLYRICS" -> synced = value
                    "LYRICS", "UNSYNCEDLYRICS" -> if (unsynced == null) unsynced = value
                }
            }
        }
        return synced ?: unsynced
    }

    // --- MP4 / M4A (©lyr atom) ---
    private fun parseMp4(header12: ByteArray, headerRead: Int, stream: InputStream): String? {
        // Scan MP4 metadata atoms (up to 6 MB safely for large files; moov is usually near start or end)
        val maxRead = 6 * 1024 * 1024
        val baos = ByteArrayOutputStream()
        baos.write(header12, 0, headerRead)
        val chunk = ByteArray(16384)
        while (baos.size() < maxRead) {
            val r = stream.read(chunk)
            if (r <= 0) break
            baos.write(chunk, 0, minOf(r, maxRead - baos.size()))
        }
        val bytes = baos.toByteArray()
        val lyrTag = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        val idx = indexOfBytes(bytes, lyrTag)
        if (idx < 4 || idx + 16 > bytes.size) return null

        // Look for child 'data' atom right inside ©lyr
        val dataTag = "data".toByteArray(StandardCharsets.ISO_8859_1)
        val dataIdx = indexOfBytes(bytes, dataTag, idx + 4, minOf(bytes.size, idx + 64))
        if (dataIdx < 4) return null

        val dataAtomSize = bigEndianInt(bytes, dataIdx - 4)
        val textStart = dataIdx + 4 + 8 // skip 'data'(4) + type/flags(4) + locale(4)
        val textLen = dataAtomSize - 16
        if (textLen <= 0 || textStart + textLen > bytes.size) return null
        return String(bytes, textStart, textLen, StandardCharsets.UTF_8).trim().takeIf { it.isNotEmpty() }
    }

    // --- Helpers ---
    private fun id3Charset(encoding: Int): Charset = when (encoding) {
        0 -> StandardCharsets.ISO_8859_1
        1 -> StandardCharsets.UTF_16
        2 -> StandardCharsets.UTF_16BE
        else -> StandardCharsets.UTF_8
    }

    private fun decodeId3String(data: ByteArray, offset: Int, length: Int, encoding: Int, charset: Charset): String {
        if (length <= 0) return ""
        return runCatching {
            if (encoding == 1 && length >= 2) {
                String(data, offset, length, StandardCharsets.UTF_16)
            } else {
                String(data, offset, length, charset)
            }
        }.getOrDefault("")
    }

    private fun skipNullTerminated(data: ByteArray, start: Int, end: Int, terminatorLen: Int): Int {
        var i = start
        if (terminatorLen == 2) {
            while (i + 1 < end) {
                if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) return i + 2
                i += 2
            }
            return end
        } else {
            while (i < end) {
                if (data[i] == 0.toByte()) return i + 1
                i++
            }
            return end
        }
    }

    private fun syncsafeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun bigEndianInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun readFully(stream: InputStream, dest: ByteArray, offset: Int, length: Int): Int {
        var total = 0
        while (total < length) {
            val r = stream.read(dest, offset + total, length - total)
            if (r <= 0) break
            total += r
        }
        return total
    }

    private fun skipBytes(stream: InputStream, count: Long) {
        var remaining = count
        val buf = ByteArray(4096)
        while (remaining > 0) {
            val skipped = stream.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                val r = stream.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                if (r <= 0) break
                remaining -= r
            }
        }
    }

    private fun indexOfAscii(haystack: ByteArray, needle: String): Int =
        indexOfBytes(haystack, needle.toByteArray(StandardCharsets.ISO_8859_1))

    private fun indexOfBytes(
        haystack: ByteArray,
        needle: ByteArray,
        start: Int = 0,
        end: Int = haystack.size,
    ): Int {
        val limit = (end - needle.size).coerceAtMost(haystack.size - needle.size)
        outer@ for (i in start..limit) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private class PrefixInputStream(
        private val prefix: ByteArray,
        private val delegate: InputStream,
    ) : InputStream() {
        private var pos = 0
        override fun read(): Int {
            return if (pos < prefix.size) prefix[pos++].toInt() and 0xFF else delegate.read()
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (pos < prefix.size) {
                val n = minOf(len, prefix.size - pos)
                System.arraycopy(prefix, pos, b, off, n)
                pos += n
                return n
            }
            return delegate.read(b, off, len)
        }
    }
}
