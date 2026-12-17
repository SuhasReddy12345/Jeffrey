package com.example.jeffrey.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.media3.common.C
import com.example.jeffrey.data.model.Song
import com.example.jeffrey.data.settings.UserSettings
import java.util.Locale

data class LiveAudioFormatInfo(
    val sampleRateHz: Int = 0,
    val channelCount: Int = 2,
    val pcmEncoding: Int = C.ENCODING_PCM_16BIT,
    val bitrateBps: Int = 0,
    val decoderName: String = "",
)

data class AudioSignalChainInfo(
    val codec: String,
    val channelLabel: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val isHiRes: Boolean,
    val gaplessEnabled: Boolean,
    val decoderName: String,
    val outputDeviceName: String,
    val outputSampleRateHz: Int,
    val bitPerfectMode: Boolean,
    val bitPerfectMixerAvailable: Boolean,
    val processingFormat: String,
    val eqEnabled: Boolean,
    val eqPresetLabel: String,
    val eqBandCount: Int,
    val stereoWideningEnabled: Boolean,
    val stereoWidthPercent: Int,
    val balanceLabel: String,
    val estimatedLatencyMs: Int,
) {
    val sampleRateKhzLabel: String
        get() {
            val sr = if (sampleRateHz > 0) sampleRateHz else 44100
            val khz = sr / 1000f
            return if (khz % 1f == 0f) "${khz.toInt()} kHz" else "%.1f kHz".format(Locale.US, khz)
        }

    val outputSampleRateKhzLabel: String
        get() {
            val sr = if (outputSampleRateHz > 0) outputSampleRateHz else 48000
            val khz = sr / 1000f
            return if (khz % 1f == 0f) "${khz.toInt()} kHz" else "%.1f kHz".format(Locale.US, khz)
        }
}

object AudioDiagnosticsResolver {

    fun buildSignalChain(
        context: Context,
        song: Song?,
        liveFormat: LiveAudioFormatInfo,
        settings: UserSettings,
        capabilities: AudioEffectsCapabilities,
    ): AudioSignalChainInfo {
        val codec = extractCodecName(song?.mimeType.orEmpty())
        val sampleRate = liveFormat.sampleRateHz.takeIf { it > 0 } ?: 44100
        val channels = liveFormat.channelCount.takeIf { it > 0 } ?: 2
        val channelLabel = when (channels) {
            1 -> "Mono (1.0)"
            2 -> "Stereo (2.0)"
            6 -> "5.1 Surround"
            else -> "$channels ch"
        }

        val bitDepth = when (liveFormat.pcmEncoding) {
            C.ENCODING_PCM_8BIT -> 8
            C.ENCODING_PCM_16BIT -> 16
            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32
            else -> if (codec == "FLAC" || codec == "ALAC" || codec == "WAV") 24 else 16
        }

        val bitrateKbps = when {
            liveFormat.bitrateBps > 0 -> liveFormat.bitrateBps / 1000
            song != null && song.bitrateBps > 0 -> song.bitrateBps / 1000
            song != null && song.durationMs > 1000 && song.sizeBytes > 0 -> ((song.sizeBytes * 8L) / song.durationMs).toInt()
            else -> 0
        }

        val isLossless = codec in setOf("FLAC", "ALAC", "WAV", "AIFF", "DSD")
        val isHiRes = isLossless || sampleRate > 48000 || bitDepth >= 24

        val decoderName = liveFormat.decoderName.ifBlank {
            "Media3 ExoPlayer (Platform MediaCodec)"
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val outputDeviceName = resolveOutputDeviceName(audioManager)
        val outputSampleRate = audioManager
            ?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
            ?.toIntOrNull()
            ?: 48000
        val framesPerBuffer = audioManager
            ?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
            ?.toIntOrNull()
            ?: 256
        val latencyMs = ((framesPerBuffer * 1000f) / outputSampleRate.coerceAtLeast(8000) * 3.5f)
            .toInt()
            .coerceIn(12, 180)

        val processingFormat = if (settings.bitPerfectMode) {
            "Bypassed (Bit-Perfect PCM)"
        } else if (liveFormat.pcmEncoding == C.ENCODING_PCM_FLOAT) {
            "Float32 PCM • ${sampleRate / 1000} kHz"
        } else {
            "PCM ${bitDepth}-bit • ${sampleRate / 1000} kHz"
        }

        return AudioSignalChainInfo(
            codec = codec,
            channelLabel = channelLabel,
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRate,
            bitDepth = bitDepth,
            isHiRes = isHiRes,
            gaplessEnabled = true,
            decoderName = decoderName,
            outputDeviceName = outputDeviceName,
            outputSampleRateHz = if (settings.bitPerfectMode && capabilities.bitPerfectHardwareAvailable) {
                sampleRate
            } else {
                outputSampleRate
            },
            bitPerfectMode = settings.bitPerfectMode,
            bitPerfectMixerAvailable = capabilities.bitPerfectHardwareAvailable,
            processingFormat = processingFormat,
            eqEnabled = !settings.bitPerfectMode && settings.eqEnabled,
            eqPresetLabel = "${settings.eqPreset.label} • Preamp ${"%+.1f".format(Locale.US, settings.eqPreampDb)} dB",
            eqBandCount = settings.eqBandCount.count,
            stereoWideningEnabled = !settings.bitPerfectMode && settings.stereoWideningEnabled,
            stereoWidthPercent = (settings.stereoWidth * 100f).toInt(),
            balanceLabel = "Center (0%)",
            estimatedLatencyMs = latencyMs,
        )
    }

    private fun extractCodecName(mimeType: String): String = when {
        mimeType.contains("flac", ignoreCase = true) -> "FLAC"
        mimeType.contains("alac", ignoreCase = true) -> "ALAC"
        mimeType.contains("wav", ignoreCase = true) -> "WAV"
        mimeType.contains("opus", ignoreCase = true) -> "OPUS"
        mimeType.contains("ogg", ignoreCase = true) || mimeType.contains("vorbis", ignoreCase = true) -> "OGG"
        mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) -> "AAC"
        mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "MP3"
        else -> mimeType.substringAfter('/').uppercase(Locale.US).ifBlank { "PCM" }
    }

    private fun resolveOutputDeviceName(audioManager: AudioManager?): String {
        if (audioManager == null) return "Device Speaker"
        return runCatching {
            val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val preferred = outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            } ?: outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
            } ?: outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            } ?: outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            }

            if (preferred == null) return@runCatching "Device Speaker"
            val name = preferred.productName?.toString()?.takeIf { it.isNotBlank() }
            when (preferred.type) {
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET ->
                    name?.let { "USB DAC ($it)" } ?: "USB Audio DAC"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET ->
                    "Wired Headphones"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET ->
                    name?.let { "Bluetooth ($it)" } ?: "Bluetooth Audio"
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone Speaker"
                else -> name ?: "Audio Output"
            }
        }.getOrDefault("Device Speaker")
    }
}
