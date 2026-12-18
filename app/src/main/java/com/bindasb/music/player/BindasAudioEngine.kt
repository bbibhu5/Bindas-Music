package com.bindasb.music.player

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import com.bindasb.music.model.AudioDspState
import com.bindasb.music.model.EqBandState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class BindasAudioEngine(private val context: Context) {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var presetReverb: PresetReverb? = null
    private var attachedSessionId: Int = 0

    private val _dspState = MutableStateFlow(AudioDspState())
    val dspState: StateFlow<AudioDspState> = _dspState.asStateFlow()

    init {
        refreshSpatializerCapabilities()
    }

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        release()
        attachedSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId).apply {
                enabled = _dspState.value.eqEnabled
            }
            equalizer = eq

            val range = eq.bandLevelRange
            val minMb = range[0]
            val maxMb = range[1]
            val bands = (0 until eq.numberOfBands).map { i ->
                val idx = i.toShort()
                EqBandState(
                    index = idx,
                    centerFreqHz = eq.getCenterFreq(idx) / 1000,
                    levelMb = eq.getBandLevel(idx),
                    minLevelMb = minMb,
                    maxLevelMb = maxMb
                )
            }
            _dspState.update { it.copy(bands = bands) }
        }

        runCatching {
            bassBoost = BassBoost(0, audioSessionId).apply {
                enabled = _dspState.value.bassBoostStrength > 0
                if (strengthSupported) {
                    setStrength(_dspState.value.bassBoostStrength.toShort())
                }
            }
        }

        runCatching {
            virtualizer = Virtualizer(0, audioSessionId).apply {
                enabled = _dspState.value.surroundStrength > 0
                if (strengthSupported) {
                    setStrength(_dspState.value.surroundStrength.toShort())
                }
            }
        }

        runCatching {
            presetReverb = PresetReverb(0, audioSessionId).apply {
                val preset = _dspState.value.reverbPreset
                enabled = preset > 0
                if (preset > 0) this.preset = preset
            }
        }

        refreshSpatializerCapabilities()
    }

    private fun refreshSpatializerCapabilities() {
        var spatialAvailable = false
        var headTracking = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            runCatching {
                val audioManager = context.getSystemService(AudioManager::class.java)
                val spatializer = audioManager?.spatializer
                if (spatializer != null) {
                    spatialAvailable = spatializer.isAvailable && spatializer.isEnabled
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        headTracking = spatializer.isHeadTrackerAvailable
                    }
                }
            }
        }
        _dspState.update {
            it.copy(
                deviceSpatializerAvailable = spatialAvailable,
                headTrackingAvailable = headTracking
            )
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        _dspState.update { it.copy(eqEnabled = enabled) }
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short) {
        runCatching { equalizer?.setBandLevel(bandIndex, levelMb) }
        _dspState.update { state ->
            state.copy(
                selectedPreset = "Custom",
                bands = state.bands.map { band ->
                    if (band.index == bandIndex) band.copy(levelMb = levelMb) else band
                }
            )
        }
    }

    fun applyPreset(presetName: String) {
        val currentBands = _dspState.value.bands
        if (currentBands.isEmpty()) {
            _dspState.update { it.copy(selectedPreset = presetName) }
            return
        }
        val curve: List<Float> = when (presetName) {
            "Flat" -> listOf(0f, 0f, 0f, 0f, 0f)
            "Bass Boost" -> listOf(0.75f, 0.45f, 0.05f, 0.10f, 0.25f)
            "Hi-Res Studio" -> listOf(0.20f, 0.10f, 0.0f, 0.22f, 0.35f)
            "Vocal Clarity" -> listOf(-0.15f, 0.15f, 0.55f, 0.45f, 0.15f)
            "3D Arena" -> listOf(0.45f, 0.15f, -0.05f, 0.30f, 0.55f)
            "Electronic" -> listOf(0.65f, 0.35f, -0.10f, 0.35f, 0.60f)
            else -> listOf(0f, 0f, 0f, 0f, 0f)
        }

        val updatedBands = currentBands.mapIndexed { idx, band ->
            val ratio = curve[idx.coerceAtMost(curve.lastIndex)]
            val targetMb = (ratio * band.maxLevelMb).toInt()
                .coerceIn(band.minLevelMb.toInt(), band.maxLevelMb.toInt()).toShort()
            runCatching { equalizer?.setBandLevel(band.index, targetMb) }
            band.copy(levelMb = targetMb)
        }

        if (presetName == "3D Arena") {
            setSurroundStrength(850)
            setReverbPreset(PresetReverb.PRESET_LARGEHALL)
        }

        _dspState.update {
            it.copy(
                eqEnabled = true,
                selectedPreset = presetName,
                bands = updatedBands
            )
        }
        runCatching { equalizer?.enabled = true }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.enabled = clamped > 0
            if (bassBoost?.strengthSupported == true) {
                bassBoost?.setStrength(clamped.toShort())
            }
        }
        _dspState.update { it.copy(bassBoostStrength = clamped) }
    }

    fun setSurroundStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            virtualizer?.enabled = clamped > 0
            if (virtualizer?.strengthSupported == true) {
                virtualizer?.setStrength(clamped.toShort())
            }
        }
        _dspState.update { it.copy(surroundStrength = clamped) }
    }

    fun setReverbPreset(preset: Short) {
        val clamped = preset.toInt().coerceIn(0, 6).toShort()
        runCatching {
            presetReverb?.enabled = clamped > 0
            if (clamped > 0) {
                presetReverb?.preset = clamped
            }
        }
        _dspState.update { it.copy(reverbPreset = clamped) }
    }

    fun setSpatialAudioEnabled(enabled: Boolean) {
        _dspState.update { it.copy(spatialAudioEnabled = enabled) }
        if (enabled && _dspState.value.surroundStrength < 400) {
            setSurroundStrength(650)
        }
    }

    fun setHiResFloatPcm(enabled: Boolean) {
        _dspState.update { it.copy(hiResFloatPcmEnabled = enabled) }
    }

    fun setAudioOffload(enabled: Boolean) {
        _dspState.update { it.copy(audioOffloadEnabled = enabled) }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { presetReverb?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        presetReverb = null
        attachedSessionId = 0
    }
}
