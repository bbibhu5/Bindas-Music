package com.bindasb.music.player

import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.bindasb.music.data.LocalAudioScanner
import com.bindasb.music.model.AudioTrackItem
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Single unified MediaLibraryService powering BOTH the Phone UI AND Android Auto.
 * Enables cross-protocol HTTP/HTTPS redirects so Audius, Radio Browser & Internet Archive
 * streams play reliably without interruption.
 */
@OptIn(UnstableApi::class)
class BindasPlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var localScanner: LocalAudioScanner

    private val trackMediaItems = mutableMapOf<String, MediaItem>()

    companion object {
        private const val ROOT_ID = "bindas_root"
        private const val FOLDER_LOCAL = "folder_local"
        private const val FOLDER_CLOUD = "folder_cloud"
    }

    override fun onCreate() {
        super.onCreate()
        BindasPlaybackHub.init(this)
        localScanner = LocalAudioScanner(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_AUTO)
            .build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("BindasMusic/1.2.1 (Android; OpenSource)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)

        val dataSourceFactory = DefaultDataSource.Factory(this, httpFactory)

        val player = ExoPlayer.Builder(this, HiResRenderersFactory(this, forceFloatPcm = true))
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    BindasPlaybackHub.audioEngine.attachToSession(audioSessionId)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    BindasPlaybackHub.audioEngine.attachToSession(player.audioSessionId)
                }
            }
        })

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, libraryCallback).build()
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootItem = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Bindas Music")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val children: List<MediaItem> = when (parentId) {
                ROOT_ID -> listOf(
                    browsableFolder(FOLDER_LOCAL, "Phone & SD Card"),
                    browsableFolder(FOLDER_CLOUD, "Open Streams & Radio")
                )
                FOLDER_LOCAL -> {
                    val cached = BindasPlaybackHub.localTracks.value
                    val tracks = if (cached.isNotEmpty()) cached else {
                        val scanned = localScanner.scanDeviceAndSdCardSync()
                        BindasPlaybackHub.updateLocalTracks(scanned)
                        scanned
                    }
                    tracks.map { toPlayableMediaItem(it) }
                }
                FOLDER_CLOUD -> {
                    BindasPlaybackHub.cloudTracks.value.map { toPlayableMediaItem(it) }
                }
                else -> emptyList()
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(children), params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = trackMediaItems[mediaId]
                ?: BindasPlaybackHub.findTrackById(mediaId)?.let { toPlayableMediaItem(it) }
                ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            return Futures.immediateFuture(LibraryResult.ofItem(item, null))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration != null) {
                    item
                } else {
                    trackMediaItems[item.mediaId]
                        ?: BindasPlaybackHub.findTrackById(item.mediaId)?.let { toPlayableMediaItem(it) }
                        ?: item
                }
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }

    private fun browsableFolder(id: String, title: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    .build()
            )
            .build()
    }

    private fun toPlayableMediaItem(track: AudioTrackItem): MediaItem {
        val item = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(track.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .setArtworkUri(track.artworkUri)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build()
            )
            .build()
        trackMediaItems[track.id] = item
        return item
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onDestroy() {
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }
}
