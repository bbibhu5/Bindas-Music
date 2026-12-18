package com.bindasb.music.player

import android.content.Context
import com.bindasb.music.data.CloudAndStreamingRepository
import com.bindasb.music.model.AudioTrackItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared state hub connecting the Phone UI and Android Auto MediaLibraryService
 * to the exact same Audio DSP engine, local tracks, and cloud streams.
 */
object BindasPlaybackHub {

    lateinit var audioEngine: BindasAudioEngine
        private set

    val cloudRepo = CloudAndStreamingRepository()

    private val _localTracks = MutableStateFlow<List<AudioTrackItem>>(emptyList())
    val localTracks: StateFlow<List<AudioTrackItem>> = _localTracks.asStateFlow()

    private val _cloudTracks = MutableStateFlow<List<AudioTrackItem>>(cloudRepo.defaultCloudStreams())
    val cloudTracks: StateFlow<List<AudioTrackItem>> = _cloudTracks.asStateFlow()

    private val trackLookup = mutableMapOf<String, AudioTrackItem>()

    @Synchronized
    fun init(context: Context) {
        if (!::audioEngine.isInitialized) {
            audioEngine = BindasAudioEngine(context.applicationContext)
        }
        _cloudTracks.value.forEach { trackLookup[it.id] = it }
    }

    fun updateLocalTracks(tracks: List<AudioTrackItem>) {
        _localTracks.value = tracks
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
