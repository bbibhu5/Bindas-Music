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
import com.bindasb.music.model.ServiceConfig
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
    val cloudTracks: List<AudioTrackItem> = emptyList(),
    val searchResults: List<AudioTrackItem> = emptyList(),
    val currentTrack: AudioTrackItem? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isScanningLocal: Boolean = false,
    val isSearchingCloud: Boolean = false,
    val selectedTab: Int = 0,
    val selectedPlatform: SourcePlatform = SourcePlatform.SPOTIFY,
    val useMonetDynamicColor: Boolean = true,
    val serviceConfig: ServiceConfig = ServiceConfig(),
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
            cloudTracks = BindasPlaybackHub.cloudTracks.value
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

        viewModelScope.launch {
            BindasPlaybackHub.cloudTracks.collect { list ->
                _uiState.update { it.copy(cloudTracks = list) }
            }
        }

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
        _uiState.update { it.copy(selectedPlatform = platform, searchResults = emptyList()) }
    }

    fun toggleMonetDynamicColor(enabled: Boolean) {
        _uiState.update { it.copy(useMonetDynamicColor = enabled) }
    }

    fun updateServiceConfig(config: ServiceConfig) {
        _uiState.update {
            it.copy(
                serviceConfig = config,
                statusMessage = "Streaming endpoints saved"
            )
        }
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

    fun addCustomCloudStream(title: String, artist: String, url: String, platform: SourcePlatform) {
        if (url.isBlank()) return
        val item = BindasPlaybackHub.cloudRepo.createCustomStreamTrack(title, artist, url, platform)
        BindasPlaybackHub.addCloudTrack(item)
        _uiState.update { it.copy(statusMessage = "Streaming ${item.title} (synced to Android Auto)") }
        playTrack(item, BindasPlaybackHub.cloudTracks.value)
    }

    fun searchPlatformCatalog(query: String) {
        val platform = _uiState.value.selectedPlatform
        val config = _uiState.value.serviceConfig
        val endpoint = when (platform) {
            SourcePlatform.JIOSAAVN -> config.jioSaavnEndpoint
            SourcePlatform.CLOUD_STREAM -> config.customCloudServerUrl
            else -> config.customCloudServerUrl
        }

        if (endpoint.isBlank()) {
            _uiState.update {
                it.copy(
                    statusMessage = "Add your ${platform.label} API/Server endpoint in Settings, or paste a direct stream URL below."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingCloud = true) }
            val results = BindasPlaybackHub.cloudRepo.searchCustomEndpoint(endpoint, query, platform)
            BindasPlaybackHub.registerTracks(results)
            _uiState.update {
                it.copy(
                    searchResults = results,
                    isSearchingCloud = false,
                    statusMessage = if (results.isEmpty()) "No streams returned from endpoint" else null
                )
            }
        }
    }

    fun playTrack(track: AudioTrackItem, queue: List<AudioTrackItem>) {
        val controller = mediaController ?: return
        val safeQueue = queue.ifEmpty { listOf(track) }
        BindasPlaybackHub.registerTracks(safeQueue)
        val startIndex = safeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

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
                currentTrack = track,
                isPlaying = true,
                positionMs = 0L,
                durationMs = track.durationMs
            )
        }

        if (track.source == SourcePlatform.LOCAL_STORAGE) {
            viewModelScope.launch {
                val (sr, br) = localScanner.inspectTrackSampleRate(track.uri)
                _uiState.update { state ->
                    val current = state.currentTrack
                    if (current?.id == track.id) {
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
