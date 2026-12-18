package com.bindasb.music.ui

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.bindasb.music.data.LocalAudioScanner
import com.bindasb.music.model.AudioDspState
import com.bindasb.music.model.AudioTrackItem
import com.bindasb.music.model.SourcePlatform
import com.bindasb.music.player.BindasAudioEngine
import com.bindasb.music.player.BindasPlaybackHub
import com.bindasb.music.player.BindasPlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val localTracks: List<AudioTrackItem> = emptyList(),
    val streamTracks: List<AudioTrackItem> = emptyList(),
    val currentTrack: AudioTrackItem? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isScanningLocal: Boolean = false,
    val isLoadingStreams: Boolean = false,
    val selectedTab: Int = 0,
    val selectedPlatform: SourcePlatform = SourcePlatform.ALL_OPEN,
    val selectedMood: String = "featured",
    val useMonetDynamicColor: Boolean = true,
    val statusMessage: String? = null
)

class BindasMusicViewModel(application: Application) : AndroidViewModel(application) {

    private val localScanner = LocalAudioScanner(application)
    val audioEngine: BindasAudioEngine
        get() = BindasPlaybackHub.audioEngine

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            localTracks = BindasPlaybackHub.localTracks.value,
            streamTracks = BindasPlaybackHub.openStreamRepo.builtInHiResStations()
        )
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()
    val dspState: StateFlow<AudioDspState> = BindasPlaybackHub.audioEngine.dspState

    init {
        BindasPlaybackHub.init(application)
        connectToPlaybackService(application)

        viewModelScope.launch {
            BindasPlaybackHub.localTracks.collect { list ->
                _uiState.update { it.copy(localTracks = list) }
            }
        }

        // Load full live Home feed immediately on launch
        loadHomeMood("featured")

        viewModelScope.launch {
            while (isActive) {
                val ctrl = mediaController
                if (ctrl != null && ctrl.isPlaying) {
                    _uiState.update {
                        it.copy(
                            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
                            durationMs = ctrl.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L)
                        )
                    }
                }
                delay(300L)
            }
        }
    }

    private fun connectToPlaybackService(application: Application) {
        val token = SessionToken(
            application,
            ComponentName(application, BindasPlaybackService::class.java)
        )
        val future = MediaController.Builder(application, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    syncStateFromController(controller)
                    controller.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _uiState.update { it.copy(isPlaying = isPlaying) }
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            syncCurrentTrackFromMediaItem(mediaItem, controller)
                        }

                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (playbackState == Player.STATE_READY) {
                                _uiState.update {
                                    it.copy(durationMs = controller.duration.coerceAtLeast(0L))
                                }
                            }
                        }
                    })
                }
            },
            ContextCompat.getMainExecutor(application)
        )
    }

    private fun syncStateFromController(controller: MediaController) {
        _uiState.update {
            it.copy(
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = controller.duration.coerceAtLeast(0L)
            )
        }
        syncCurrentTrackFromMediaItem(controller.currentMediaItem, controller)
    }

    private fun syncCurrentTrackFromMediaItem(mediaItem: MediaItem?, controller: MediaController) {
        if (mediaItem == null) return
        val matched = BindasPlaybackHub.findTrackById(mediaItem.mediaId)
        if (matched != null) {
            _uiState.update {
                it.copy(
                    currentTrack = matched,
                    durationMs = controller.duration.coerceAtLeast(matched.durationMs)
                )
            }
        } else {
            val md = mediaItem.mediaMetadata
            val uri = mediaItem.localConfiguration?.uri ?: return
            _uiState.update {
                it.copy(
                    currentTrack = AudioTrackItem(
                        id = mediaItem.mediaId.ifBlank { uri.toString() },
                        title = md.title?.toString() ?: "Now Playing",
                        artist = md.artist?.toString() ?: "Bindas Music",
                        album = md.albumTitle?.toString() ?: "",
                        durationMs = controller.duration.coerceAtLeast(0L),
                        uri = uri,
                        artworkUri = md.artworkUri
                    )
                )
            }
        }
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
    }

    fun selectStreamingPlatform(platform: SourcePlatform) {
        _uiState.update { it.copy(selectedPlatform = platform) }
        if (platform == SourcePlatform.DIRECT_URL) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStreams = true) }
            val tracks = when (platform) {
                SourcePlatform.ALL_OPEN -> BindasPlaybackHub.openStreamRepo.fetchHomeFeed(_uiState.value.selectedMood)
                SourcePlatform.ARCHIVE_AUDIO -> BindasPlaybackHub.openStreamRepo.searchArchiveAudio("indian classical devotional")
                SourcePlatform.OPEN_RADIO -> BindasPlaybackHub.openStreamRepo.fetchOpenRadioFeatured("india")
                    .ifEmpty { BindasPlaybackHub.openStreamRepo.builtInHiResStations() }
                SourcePlatform.AUDIUS -> BindasPlaybackHub.openStreamRepo.fetchAudiusTrending()
                else -> BindasPlaybackHub.openStreamRepo.builtInHiResStations()
            }
            if (tracks.isNotEmpty()) {
                BindasPlaybackHub.updateCloudTracks(tracks)
            }
            _uiState.update {
                it.copy(
                    streamTracks = tracks,
                    isLoadingStreams = false
                )
            }
        }
    }

    fun loadHomeMood(mood: String) {
        _uiState.update { it.copy(selectedMood = mood, selectedPlatform = SourcePlatform.ALL_OPEN) }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStreams = true) }
            val tracks = BindasPlaybackHub.openStreamRepo.fetchHomeFeed(mood)
            BindasPlaybackHub.updateCloudTracks(tracks)
            _uiState.update {
                it.copy(
                    streamTracks = tracks,
                    isLoadingStreams = false
                )
            }
        }
    }

    fun searchOpenStreams(query: String) {
        val platform = _uiState.value.selectedPlatform
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingStreams = true, statusMessage = null) }
            val results = when (platform) {
                SourcePlatform.ALL_OPEN -> BindasPlaybackHub.openStreamRepo.searchAllOpenSources(query)
                SourcePlatform.ARCHIVE_AUDIO -> BindasPlaybackHub.openStreamRepo.searchArchiveAudio(query)
                SourcePlatform.OPEN_RADIO -> BindasPlaybackHub.openStreamRepo.searchOpenRadio(query)
                SourcePlatform.AUDIUS -> BindasPlaybackHub.openStreamRepo.searchAudius(query)
                else -> emptyList()
            }
            if (results.isNotEmpty()) {
                BindasPlaybackHub.updateCloudTracks(results)
            }
            _uiState.update {
                it.copy(
                    streamTracks = results,
                    isLoadingStreams = false,
                    statusMessage = if (results.isEmpty()) "No open tracks found for '$query'. Try another title or tap a mood chip below." else null
                )
            }
        }
    }

    fun addAndPlayDirectUrl(title: String, url: String) {
        if (url.isBlank()) return
        val item = BindasPlaybackHub.openStreamRepo.createCustomStreamTrack(title, url)
        BindasPlaybackHub.addCloudTrack(item)
        _uiState.update { it.copy(streamTracks = BindasPlaybackHub.cloudTracks.value) }
        playTrack(item, BindasPlaybackHub.cloudTracks.value)
    }

    fun toggleMonetDynamicColor(enabled: Boolean) {
        _uiState.update { it.copy(useMonetDynamicColor = enabled) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun scanLocalMusic() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningLocal = true) }
            val found = localScanner.scanDeviceAndSdCard()
            BindasPlaybackHub.updateLocalTracks(found)
            _uiState.update {
                it.copy(
                    isScanningLocal = false,
                    statusMessage = if (found.isEmpty()) "No local audio files found yet" else "Indexed ${found.size} tracks for Phone & Android Auto"
                )
            }
        }
    }

    fun playTrack(track: AudioTrackItem, queue: List<AudioTrackItem>) {
        viewModelScope.launch {
            val resolvedTrack = if (track.archiveIdentifier != null) {
                _uiState.update { it.copy(statusMessage = "Loading audio stream from Internet Archive...") }
                val res = BindasPlaybackHub.openStreamRepo.resolveArchiveAudioTrack(track)
                _uiState.update { it.copy(statusMessage = null) }
                res
            } else {
                track
            }

            val controller = mediaController ?: return@launch
            val safeQueue = queue.map { if (it.id == track.id) resolvedTrack else it }.ifEmpty { listOf(resolvedTrack) }
            BindasPlaybackHub.registerTracks(safeQueue)
            val startIndex = safeQueue.indexOfFirst { it.id == resolvedTrack.id }.coerceAtLeast(0)

            val mediaItems = safeQueue.map { item ->
                MediaItem.Builder()
                    .setMediaId(item.id)
                    .setUri(item.uri)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(item.title)
                            .setArtist(item.artist)
                            .setAlbumTitle(item.album)
                            .setArtworkUri(item.artworkUri)
                            .setIsBrowsable(false)
                            .setIsPlayable(true)
                            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                            .build()
                    )
                    .build()
            }

            controller.setMediaItems(mediaItems, startIndex, 0L)
            controller.prepare()
            controller.play()

            _uiState.update {
                it.copy(
                    currentTrack = resolvedTrack,
                    isPlaying = true,
                    positionMs = 0L,
                    durationMs = resolvedTrack.durationMs
                )
            }

            if (resolvedTrack.source == SourcePlatform.LOCAL_STORAGE) {
                val (sr, br) = localScanner.inspectTrackSampleRate(resolvedTrack.uri)
                _uiState.update { state ->
                    val current = state.currentTrack
                    if (current?.id == resolvedTrack.id) {
                        state.copy(currentTrack = current.copy(sampleRateHz = sr, bitrateKbps = br))
                    } else state
                }
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        }
    }

    override fun onCleared() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
