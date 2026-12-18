package com.bindasb.music.player

import android.content.Context
import com.bindasb.music.data.OpenMusicStreamRepository
import com.bindasb.music.model.AudioTrackItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared hub connecting Phone UI and Android Auto MediaLibraryService
 * to the same Audio DSP engine, local library, and open-source streams.
 */
object BindasPlaybackHub {

    lateinit var audioEngine: BindasAudioEngine
        private set

    val openStreamRepo = OpenMusicStreamRepository()

    private val _localTracks = MutableStateFlow<List<AudioTrackItem>>(emptyList())
    val localTracks: StateFlow<List<AudioTrackItem>> = _localTracks.asStateFlow()

    private val _cloudTracks = MutableStateFlow<List<AudioTrackItem>>(emptyList())
    val cloudTracks: StateFlow<List<AudioTrackItem>> = _cloudTracks.asStateFlow()

    private val trackLookup = mutableMapOf<String, AudioTrackItem>()

    @Synchronized
    fun init(context: Context) {
        if (!::audioEngine.isInitialized) {
            audioEngine = BindasAudioEngine(context.applicationContext)
        }
    }

    fun updateLocalTracks(tracks: List<AudioTrackItem>) {
        _localTracks.value = tracks
        tracks.forEach { trackLookup[it.id] = it }
    }

    fun updateCloudTracks(tracks: List<AudioTrackItem>) {
        _cloudTracks.value = tracks
        tracks.forEach { trackLookup[it.id] = it }
    }

    fun addCloudTrack(track: AudioTrackItem) {
        val updated = listOf(track) + _cloudTracks.value.filterNot { it.id == track.id }
        _cloudTracks.value = updated
        trackLookup[track.id] = track
    }

    fun registerTracks(tracks: List<AudioTrackItem>) {
        tracks.forEach { trackLookup[it.id] = it }
    }

    fun findTrackById(id: String): AudioTrackItem? = trackLookup[id]
}
