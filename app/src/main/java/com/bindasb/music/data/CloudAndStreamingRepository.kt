package com.bindasb.music.data

import android.net.Uri
import com.bindasb.music.model.AudioTrackItem
import com.bindasb.music.model.SourcePlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class CloudAndStreamingRepository {

    fun defaultCloudStreams(): List<AudioTrackItem> = listOf(
        AudioTrackItem(
            id = "cloud_sample_1",
            title = "Ambient Horizon (Hi-Res Test)",
            artist = "Bindas Cloud Radio",
            album = "Spatial Showcase",
            durationMs = 212_000L,
            uri = Uri.parse("https://storage.googleapis.com/exoplayer-test-media-0/play.mp3"),
            source = SourcePlatform.CLOUD_STREAM,
            sampleRateHz = 48000,
            bitrateKbps = 320,
            mimeType = "audio/mpeg",
            folderName = "Cloud"
        ),
        AudioTrackItem(
            id = "cloud_sample_2",
            title = "Jazz In Paris (Lossless Test)",
            artist = "Media3 Reference Stream",
            album = "Acoustic Lab",
            durationMs = 104_000L,
            uri = Uri.parse("https://storage.googleapis.com/exoplayer-test-media-0/Jazz_In_Paris.mp3"),
            source = SourcePlatform.CLOUD_STREAM,
            sampleRateHz = 48000,
            bitrateKbps = 320,
            mimeType = "audio/mpeg",
            folderName = "Cloud"
        )
    )

    fun createCustomStreamTrack(
        title: String,
        artist: String,
        streamUrl: String,
        platform: SourcePlatform
    ): AudioTrackItem {
        val cleanUrl = streamUrl.trim()
        val mime = when {
            cleanUrl.endsWith(".flac", ignoreCase = true) -> "audio/flac"
            cleanUrl.endsWith(".wav", ignoreCase = true) -> "audio/wav"
            cleanUrl.endsWith(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
            cleanUrl.endsWith(".mpd", ignoreCase = true) -> "application/dash+xml"
            else -> "audio/mpeg"
        }
        return AudioTrackItem(
            id = "stream_${cleanUrl.hashCode()}",
            title = title.ifBlank { "Cloud Stream" },
            artist = artist.ifBlank { platform.label },
            album = platform.label,
            durationMs = 0L,
            uri = Uri.parse(cleanUrl),
            source = platform,
            sampleRateHz = if (mime.contains("flac") || mime.contains("wav")) 96000 else 48000,
            bitrateKbps = if (mime.contains("flac")) 1411 else 320,
            mimeType = mime,
            folderName = platform.label
        )
    }

    suspend fun searchCustomEndpoint(
        baseEndpoint: String,
        query: String,
        platform: SourcePlatform
    ): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        if (baseEndpoint.isBlank() || query.isBlank()) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val sep = if (baseEndpoint.contains("?")) "&" else "?"
            val url = URL("${baseEndpoint.trim()}${sep}query=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            if (conn.responseCode !in 200..299) return@withContext emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseGenericCatalogJson(body, platform)
        }.getOrDefault(emptyList())
    }

    private fun parseGenericCatalogJson(body: String, platform: SourcePlatform): List<AudioTrackItem> {
        val results = mutableListOf<AudioTrackItem>()
        val root = JSONObject(body)
        val arr = root.optJSONArray("results")
            ?: root.optJSONObject("data")?.optJSONArray("results")
            ?: return emptyList()

        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val streamUrl = item.optString("streamUrl").ifBlank {
                item.optString("url")
            }
            if (streamUrl.isBlank()) continue
            val title = item.optString("title").ifBlank { item.optString("name", "Untitled") }
            val artist = item.optString("artist").ifBlank { platform.label }
            val album = item.optString("album").ifBlank { platform.label }
            val art = item.optString("artworkUrl").takeIf { it.isNotBlank() }?.let(Uri::parse)
            val durationMs = item.optLong("durationMs", 0L)

            results.add(
                AudioTrackItem(
                    id = "${platform.name}_${i}_${streamUrl.hashCode()}",
                    title = title,
                    artist = artist,
                    album = album,
                    durationMs = durationMs,
                    uri = Uri.parse(streamUrl),
                    artworkUri = art,
                    source = platform,
                    sampleRateHz = 48000,
                    bitrateKbps = 320,
                    mimeType = "audio/mpeg",
                    folderName = platform.label
                )
            )
        }
        return results
    }
}
