package com.example.jeffrey.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.media.audiofx.BassBoost
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.example.jeffrey.data.settings.EqBandCount
import com.example.jeffrey.data.settings.EqPreset
import com.example.jeffrey.data.settings.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class EqBandInfo(
    val index: Int,
    val centerFreqHz: Int,
) {
    val label: String
        get() = if (centerFreqHz >= 1000) {
            val khz = centerFreqHz / 1000f
            if (khz % 1f == 0f) "${khz.toInt()}k" else "%.1fk".format(Locale.US, khz)
        } else {
            "$centerFreqHz"
        }
}

data class AudioEffectsCapabilities(
    val isAttached: Boolean = false,
    val eqSupported: Boolean = true,
    val bassBoostSupported: Boolean = true,
    val bitPerfectHardwareAvailable: Boolean = false,
    val minLevelDb: Float = -12f,
    val maxLevelDb: Float = 12f,
    val bands: List<EqBandInfo> = bandsFor(EqBandCount.BANDS_10),
) {
    companion object {
        fun bandsFor(bandCount: EqBandCount): List<EqBandInfo> {
            return IsoEqFrequencies.frequenciesFor(bandCount).mapIndexed { idx, hz ->
                EqBandInfo(index = idx, centerFreqHz = hz)
            }
        }
    }
}

@OptIn(UnstableApi::class)
class AudioEffectsEngine(private val context: Context) {

    val graphicEqProcessor = GraphicEqAudioProcessor()
    val stereoProcessor = StereoWideningAudioProcessor()
    val visualizerProcessor = AudioVisualizerProcessor()

    private val lock = Any()
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var lastSettings: UserSettings = UserSettings()

    private val _capabilities = MutableStateFlow(AudioEffectsCapabilities())
    val capabilities: StateFlow<AudioEffectsCapabilities> = _capabilities.asStateFlow()

    private val _liveFormat = MutableStateFlow(LiveAudioFormatInfo())
    val liveFormat: StateFlow<LiveAudioFormatInfo> = _liveFormat.asStateFlow()

    fun updateLiveAudioFormat(
        sampleRateHz: Int? = null,
        channelCount: Int? = null,
        pcmEncoding: Int? = null,
        bitrateBps: Int? = null,
        decoderName: String? = null,
    ) {
        val current = _liveFormat.value
        _liveFormat.value = current.copy(
            sampleRateHz = sampleRateHz?.takeIf { it > 0 } ?: current.sampleRateHz,
            channelCount = channelCount?.takeIf { it > 0 } ?: current.channelCount,
            pcmEncoding = pcmEncoding?.takeIf { it != C.ENCODING_INVALID && it != 0 } ?: current.pcmEncoding,
            bitrateBps = bitrateBps?.takeIf { it > 0 } ?: current.bitrateBps,
            decoderName = decoderName?.takeIf { it.isNotBlank() } ?: current.decoderName,
        )
    }

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return

        synchronized(lock) {
            if (attachedSessionId == audioSessionId && bassBoost != null) {
                applySettingsLocked(lastSettings)
                return
            }

            releaseEffectsLocked()
            attachedSessionId = audioSessionId

            var bassSupported = false
            runCatching {
                val bb = BassBoost(0, audioSessionId)
                if (bb.strengthSupported) {
                    bassBoost = bb
                    bassSupported = true
                } else {
                    bb.release()
                }
            }

            val bitPerfectSupported = checkBitPerfectHardwareSupport()

            _capabilities.value = _capabilities.value.copy(
                isAttached = true,
                eqSupported = true,
                bassBoostSupported = bassSupported,
                bitPerfectHardwareAvailable = bitPerfectSupported,
                bands = AudioEffectsCapabilities.bandsFor(lastSettings.eqBandCount),
            )

            applySettingsLocked(lastSettings)
        }
    }

    fun applySettings(settings: UserSettings) {
        synchronized(lock) {
            lastSettings = settings
            _capabilities.value = _capabilities.value.copy(
                bands = AudioEffectsCapabilities.bandsFor(settings.eqBandCount),
            )
            applySettingsLocked(settings)
        }
    }

    fun release() {
        synchronized(lock) {
            releaseEffectsLocked()
            attachedSessionId = C.AUDIO_SESSION_ID_UNSET
            _capabilities.value = _capabilities.value.copy(isAttached = false)
        }
    }

    fun presetLevelsDb(preset: EqPreset, bandCount: EqBandCount = lastSettings.eqBandCount): List<Float> {
        val freqs = IsoEqFrequencies.frequenciesFor(bandCount)
        return freqs.map { hz ->
            val targetDb = when (preset) {
                EqPreset.FLAT -> 0f
                EqPreset.BASS_BOOST -> when {
                    hz <= 80 -> 6.0f
                    hz <= 200 -> 4.2f
                    hz <= 500 -> 1.5f
                    hz <= 2000 -> 0f
                    else -> 0.5f
                }
                EqPreset.VOCAL -> when {
                    hz <= 125 -> -2.5f
                    hz <= 315 -> -1.0f
                    hz <= 1000 -> 2.5f
                    hz <= 4000 -> 4.2f
                    hz <= 8000 -> 2.0f
                    else -> 0.5f
                }
                EqPreset.TREBLE -> when {
                    hz <= 160 -> -1.5f
                    hz <= 500 -> -0.5f
                    hz <= 2000 -> 1.2f
                    hz <= 6300 -> 4.0f
                    else -> 6.0f
                }
                EqPreset.HIP_HOP -> when {
                    hz <= 80 -> 5.8f
                    hz <= 250 -> 3.5f
                    hz <= 1000 -> -1.0f
                    hz <= 4000 -> 2.0f
                    else -> 3.5f
                }
                EqPreset.ELECTRONIC -> when {
                    hz <= 80 -> 5.5f
                    hz <= 250 -> 2.2f
                    hz <= 1000 -> -1.5f
                    hz <= 4000 -> 2.8f
                    else -> 5.0f
                }
                EqPreset.CUSTOM -> 0f
            }
            targetDb.coerceIn(-12f, 12f)
        }
    }

    fun resolveBandLevels(settings: UserSettings): List<Float> {
        val count = settings.eqBandCount.count
        if (settings.eqBandLevelsDb.size == count) {
            return settings.eqBandLevelsDb.map { it.coerceIn(-12f, 12f) }
        }
        return if (settings.eqPreset != EqPreset.CUSTOM) {
            presetLevelsDb(settings.eqPreset, settings.eqBandCount)
        } else {
            List(count) { idx ->
                settings.eqBandLevelsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
            }
        }
    }

    private fun applySettingsLocked(settings: UserSettings) {
        val bitPerfect = settings.bitPerfectMode
        applyBitPerfectMixerIfSupported(bitPerfect)

        if (bitPerfect) {
            // Bit-Perfect lockout: bypass ALL software DSP and hardware effects completely
            graphicEqProcessor.updateConfiguration(
                isEnabled = false,
                bandCount = settings.eqBandCount,
                gainsDb = emptyList(),
                preampDb = 0f,
                autoPreampLimiter = false,
            )
            stereoProcessor.enabled = false
            stereoProcessor.widthFactor = 1.0f
            runCatching { bassBoost?.enabled = false }
            return
        }

        // 1. Multi-Band Biquad Graphic EQ + Preamp + Headroom Limiter
        val resolvedBands = resolveBandLevels(settings)
        graphicEqProcessor.updateConfiguration(
            isEnabled = settings.eqEnabled,
            bandCount = settings.eqBandCount,
            gainsDb = resolvedBands,
            preampDb = settings.eqPreampDb,
            autoPreampLimiter = settings.eqAutoPreampLimiter,
        )

        // 2. Stereo Widening (PCM AudioProcessor)
        stereoProcessor.enabled = settings.stereoWideningEnabled
        stereoProcessor.widthFactor = settings.stereoWidth.coerceIn(0f, 2f)

        // 3. Hardware BassBoost
        bassBoost?.let { bb ->
            runCatching {
                val active = settings.eqEnabled && settings.bassBoostStrength > 0
                bb.enabled = active
                bb.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
            }
        }
    }

    private fun checkBitPerfectHardwareSupport(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return false
        return runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return@runCatching false
            val usbDevices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .filter {
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
            usbDevices.any { device ->
                audioManager.getSupportedMixerAttributes(device)
                    .any { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
            }
        }.getOrDefault(false)
    }

    private fun applyBitPerfectMixerIfSupported(enable: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val mediaAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            val usbDevices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .filter {
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }

            for (device in usbDevices) {
                if (enable) {
                    val bitPerfectAttr = audioManager.getSupportedMixerAttributes(device)
                        .firstOrNull { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
                    if (bitPerfectAttr != null) {
                        audioManager.setPreferredMixerAttributes(mediaAttrs, device, bitPerfectAttr)
                    }
                } else {
                    audioManager.clearPreferredMixerAttributes(mediaAttrs, device)
                }
            }
        }
    }

    private fun releaseEffectsLocked() {
        runCatching { bassBoost?.release() }
        bassBoost = null
    }
}
