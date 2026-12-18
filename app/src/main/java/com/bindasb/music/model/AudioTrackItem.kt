package com.bindasb.music.model

import android.net.Uri

enum class SourcePlatform(val label: String) {
    LOCAL_STORAGE("Phone & SD Card"),
    ALL_OPEN("All Open"),
    ARCHIVE_AUDIO("Archive Audio"),
    OPEN_RADIO("Open Radio"),
    AUDIUS("Audius"),
    DIRECT_URL("Direct URL")
}

data class AudioTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val artworkUri: Uri? = null,
    val source: SourcePlatform = SourcePlatform.LOCAL_STORAGE,
    val sampleRateHz: Int = 44100,
    val bitrateKbps: Int = 320,
    val mimeType: String = "audio/mpeg",
    val folderName: String = "Music",
    val archiveIdentifier: String? = null
) {
    val isHiRes: Boolean
        get() = sampleRateHz > 48000 ||
            mimeType.contains("flac", ignoreCase = true) ||
            mimeType.contains("wav", ignoreCase = true) ||
            mimeType.contains("alac", ignoreCase = true) ||
            bitrateKbps >= 900

    val qualityBadge: String
        get() {
            val khz = if (sampleRateHz >= 1000) {
                val formatted = sampleRateHz / 1000f
                if (formatted % 1f == 0f) "${formatted.toInt()} kHz" else "${"%.1f".format(formatted)} kHz"
            } else {
                "44.1 kHz"
            }
            return when {
                mimeType.contains("flac", ignoreCase = true) -> "HI-RES FLAC · $khz"
                mimeType.contains("wav", ignoreCase = true) -> "PCM WAV · $khz"
                isHiRes -> "HI-RES · $khz"
                source == SourcePlatform.OPEN_RADIO && bitrateKbps > 0 -> "LIVE ${bitrateKbps} kbps · ${mimeType.substringAfter('/').uppercase()}"
                source == SourcePlatform.OPEN_RADIO -> "LIVE RADIO · HQ"
                bitrateKbps > 0 -> "${bitrateKbps} kbps · $khz"
                else -> "OPEN STREAM · $khz"
            }
        }
}

data class EqBandState(
    val index: Short,
    val centerFreqHz: Int,
    val levelMb: Short,
    val minLevelMb: Short,
    val maxLevelMb: Short
)

data class AudioDspState(
    val eqEnabled: Boolean = true,
    val bands: List<EqBandState> = emptyList(),
    val presets: List<String> = listOf("Flat", "Bass Boost", "Hi-Res Studio", "Vocal Clarity", "3D Arena", "Electronic"),
    val selectedPreset: String = "Hi-Res Studio",
    val bassBoostStrength: Int = 350,
    val surroundStrength: Int = 450,
    val spatialAudioEnabled: Boolean = true,
    val deviceSpatializerAvailable: Boolean = false,
    val headTrackingAvailable: Boolean = false,
    val reverbPreset: Short = 0,
    val hiResFloatPcmEnabled: Boolean = true,
    val audioOffloadEnabled: Boolean = false
)
