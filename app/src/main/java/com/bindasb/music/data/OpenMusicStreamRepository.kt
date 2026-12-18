package com.bindasb.music.data

import android.net.Uri
import com.bindasb.music.model.AudioTrackItem
import com.bindasb.music.model.SourcePlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 100% Open-Source, Zero-API-Key, Ad-Free Music Streaming Repository.
 *
 * Streams directly from public open-source music catalogs:
 * 1. Audius Decentralized Music Network (full-length tracks, zero API key)
 * 2. Radio Browser Community Directory (45,000+ live stations incl. FLAC/320kbps & Hindi/Bollywood)
 * 3. Internet Archive Open-Source & Netlabel Audio (Lossless FLAC & MP3)
 * 4. Direct Hi-Res / HLS / DASH / MP3 / FLAC URLs
 */
class OpenMusicStreamRepository {

    companion object {
        private const val USER_AGENT = "BindasMusic/1.2.1 (Android; OpenSource; BhupatiSahu)"
        private val RADIO_MIRRORS = listOf(
            "https://de1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info",
            "https://at1.api.radio-browser.info"
        )
    }

    private fun httpGet(urlString: String): String? {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 10000
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        }.getOrNull()
    }

    // -----------------------------------------------------------------------
    // 1. AUDIUS — Open-Source Decentralized Music (Trending & Search, No Key)
    // -----------------------------------------------------------------------
    suspend fun fetchAudiusTrending(): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val body = httpGet("https://api.audius.co/v1/tracks/trending?app_name=BindasMusic")
            ?: return@withContext emptyList()
        parseAudiusTracks(body)
    }

    suspend fun searchAudius(query: String): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext fetchAudiusTrending()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val body = httpGet("https://api.audius.co/v1/tracks/search?query=$encoded&app_name=BindasMusic")
            ?: return@withContext emptyList()
        parseAudiusTracks(body)
    }

    private fun parseAudiusTracks(body: String): List<AudioTrackItem> {
        val list = mutableListOf<AudioTrackItem>()
        runCatching {
            val data = JSONObject(body).optJSONArray("data") ?: return@runCatching
            for (i in 0 until data.length().coerceAtMost(30)) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                val title = item.optString("title", "Untitled")
                val artist = item.optJSONObject("user")?.optString("name").orEmpty().ifBlank { "Independent Artist" }
                val genre = item.optString("genre", "Audius Open").ifBlank { "Audius Open" }
                val durationSec = item.optLong("duration", 0L)
                val artworkObj = item.optJSONObject("artwork")
                val artUrl = artworkObj?.optString("480x480")?.takeIf { it.isNotBlank() }
                    ?: artworkObj?.optString("150x150")?.takeIf { it.isNotBlank() }
                val streamUri = Uri.parse("https://api.audius.co/v1/tracks/$id/stream?app_name=BindasMusic")

                list.add(
                    AudioTrackItem(
                        id = "audius_$id",
                        title = title,
                        artist = artist,
                        album = genre,
                        durationMs = durationSec * 1000L,
                        uri = streamUri,
                        artworkUri = artUrl?.let(Uri::parse),
                        source = SourcePlatform.AUDIUS,
                        sampleRateHz = 48000,
                        bitrateKbps = 320,
                        mimeType = "audio/mpeg",
                        folderName = "Audius"
                    )
                )
            }
        }
        return list
    }

    // -----------------------------------------------------------------------
    // 2. RADIO BROWSER — Open-Source 45,000+ Live Stations (No Key)
    // -----------------------------------------------------------------------
    suspend fun fetchOpenRadioFeatured(tagOrMood: String = ""): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val path = when (tagOrMood.lowercase()) {
            "flac" -> "/json/stations/search?codec=FLAC&hidebroken=true&order=clickcount&reverse=true&limit=25"
            "bollywood" -> "/json/stations/search?tag=bollywood&hidebroken=true&order=clickcount&reverse=true&limit=25"
            "hindi" -> "/json/stations/search?tag=hindi&hidebroken=true&order=clickcount&reverse=true&limit=25"
            "lofi" -> "/json/stations/search?tag=lofi&hidebroken=true&order=clickcount&reverse=true&limit=25"
            "india" -> "/json/stations/search?countrycode=IN&hidebroken=true&order=clickcount&reverse=true&limit=25"
            else -> "/json/stations/search?bitrateMin=192&hidebroken=true&order=clickcount&reverse=true&limit=25"
        }
        for (mirror in RADIO_MIRRORS) {
            val body = httpGet("$mirror$path")
            if (!body.isNullOrBlank()) {
                val parsed = parseRadioStations(body)
                if (parsed.isNotEmpty()) return@withContext parsed
            }
        }
        emptyList()
    }

    suspend fun searchOpenRadio(query: String): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext fetchOpenRadioFeatured("india")
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val path = "/json/stations/search?name=$encoded&hidebroken=true&order=clickcount&reverse=true&limit=25"
        for (mirror in RADIO_MIRRORS) {
            val body = httpGet("$mirror$path")
            if (!body.isNullOrBlank()) {
                val parsed = parseRadioStations(body)
                if (parsed.isNotEmpty()) return@withContext parsed
            }
        }
        emptyList()
    }

    private fun parseRadioStations(body: String): List<AudioTrackItem> {
        val list = mutableListOf<AudioTrackItem>()
        runCatching {
            val arr = JSONArray(body)
            for (i in 0 until arr.length().coerceAtMost(30)) {
                val st = arr.optJSONObject(i) ?: continue
                val url = st.optString("url_resolved").ifBlank { st.optString("url") }.trim()
                if (url.isBlank()) continue
                val uuid = st.optString("stationuuid").ifBlank { url.hashCode().toString() }
                val name = st.optString("name", "Open Radio").trim()
                val country = st.optString("country", "Global").trim()
                val tags = st.optString("tags", "Live Radio").split(",").take(2).joinToString(" · ")
                val favicon = st.optString("favicon").trim().takeIf { it.startsWith("http") }
                val bitrate = st.optInt("bitrate", 128)
                val codec = st.optString("codec", "MP3").uppercase()
                val mime = when {
                    codec.contains("FLAC") -> "audio/flac"
                    codec.contains("AAC") -> "audio/aac"
                    codec.contains("OGG") -> "audio/ogg"
                    else -> "audio/mpeg"
                }

                list.add(
                    AudioTrackItem(
                        id = "radio_$uuid",
                        title = name,
                        artist = if (country.isNotBlank()) "$country · $tags" else tags,
                        album = "Open Radio",
                        durationMs = 0L,
                        uri = Uri.parse(url),
                        artworkUri = favicon?.let(Uri::parse),
                        source = SourcePlatform.OPEN_RADIO,
                        sampleRateHz = if (mime.contains("flac")) 96000 else 48000,
                        bitrateKbps = bitrate,
                        mimeType = mime,
                        folderName = "Open Radio"
                    )
                )
            }
        }
        return list
    }

    // -----------------------------------------------------------------------
    // 3. INTERNET ARCHIVE — Open-Source Lossless FLAC & MP3 (No Key)
    // -----------------------------------------------------------------------
    suspend fun searchArchiveFlac(query: String): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val term = query.trim().ifBlank { "ambient instrumental" }
        val q = URLEncoder.encode("($term) AND mediatype:audio AND collection:(opensource_audio OR netlabels)", "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier,title,creator&rows=18&page=1&output=json"
        val body = httpGet(url) ?: return@withContext emptyList()
        val list = mutableListOf<AudioTrackItem>()

        runCatching {
            val docs = JSONObject(body)
                .optJSONObject("response")
                ?.optJSONArray("docs") ?: return@runCatching

            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val id = doc.optString("identifier")
                if (id.isBlank()) continue
                val title = doc.optString("title", id)
                val creator = doc.optString("creator", "Internet Archive").ifBlank { "Internet Archive" }

                list.add(
                    AudioTrackItem(
                        id = "archive_$id",
                        title = title,
                        artist = creator,
                        album = "Internet Archive Open Audio",
                        durationMs = 0L,
                        uri = Uri.parse("https://archive.org/details/$id"),
                        artworkUri = Uri.parse("https://archive.org/services/img/$id"),
                        source = SourcePlatform.ARCHIVE_FLAC,
                        sampleRateHz = 96000,
                        bitrateKbps = 1411,
                        mimeType = "audio/flac",
                        folderName = "Archive FLAC",
                        archiveIdentifier = id
                    )
                )
            }
        }
        list
    }

    /**
     * Resolves an Internet Archive item identifier to its highest-quality direct .flac or .mp3 URL.
     */
    suspend fun resolveArchiveAudioTrack(track: AudioTrackItem): AudioTrackItem = withContext(Dispatchers.IO) {
        val identifier = track.archiveIdentifier ?: return@withContext track
        val body = httpGet("https://archive.org/metadata/$identifier") ?: return@withContext track

        runCatching {
            val files = JSONObject(body).optJSONArray("files") ?: return@withContext track
            var flacFile: String? = null
            var mp3File: String? = null
            var oggFile: String? = null

            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name")
                if (name.isBlank()) continue
                val lower = name.lowercase()
                when {
                    lower.endsWith(".flac") && flacFile == null -> flacFile = name
                    lower.endsWith(".mp3") && mp3File == null -> mp3File = name
                    lower.endsWith(".ogg") && oggFile == null -> oggFile = name
                }
            }

            val chosen = flacFile ?: mp3File ?: oggFile ?: return@withContext track
            val encodedPath = chosen.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
            val directUrl = "https://archive.org/download/$identifier/$encodedPath"
            val isFlac = chosen.lowercase().endsWith(".flac")

            track.copy(
                uri = Uri.parse(directUrl),
                mimeType = if (isFlac) "audio/flac" else "audio/mpeg",
                sampleRateHz = if (isFlac) 96000 else 44100,
                bitrateKbps = if (isFlac) 1411 else 320,
                archiveIdentifier = null
            )
        }.getOrDefault(track)
    }

    // -----------------------------------------------------------------------
    // 4. DIRECT URL STREAM
    // -----------------------------------------------------------------------
    fun createCustomStreamTrack(title: String, streamUrl: String): AudioTrackItem {
        val cleanUrl = streamUrl.trim()
        val mime = when {
            cleanUrl.endsWith(".flac", ignoreCase = true) -> "audio/flac"
            cleanUrl.endsWith(".wav", ignoreCase = true) -> "audio/wav"
            cleanUrl.endsWith(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
            cleanUrl.endsWith(".mpd", ignoreCase = true) -> "application/dash+xml"
            else -> "audio/mpeg"
        }
        return AudioTrackItem(
            id = "direct_${cleanUrl.hashCode()}",
            title = title.ifBlank { "Direct Stream" },
            artist = "Direct Open Stream",
            album = "Direct URL",
            durationMs = 0L,
            uri = Uri.parse(cleanUrl),
            source = SourcePlatform.DIRECT_URL,
            sampleRateHz = if (mime.contains("flac") || mime.contains("wav")) 96000 else 48000,
            bitrateKbps = if (mime.contains("flac")) 1411 else 320,
            mimeType = mime,
            folderName = "Direct URL"
        )
    }
}
