package com.bindasb.music.data

import android.net.Uri
import com.bindasb.music.model.AudioTrackItem
import com.bindasb.music.model.SourcePlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 100% Open-Source, Zero-API-Key, Ad-Free Multi-Source Streaming Repository.
 *
 * Searches and streams in parallel across:
 * 1. Internet Archive Public Audio (Devotional, Bhajans, Classical, World, FLAC & MP3)
 * 2. Radio Browser Open Directory (45,000+ live stations incl. India, Bollywood, Bhakti, FLAC & Lo-Fi)
 * 3. Audius Decentralized Network (Dynamic discovery-node resolution + full tracks)
 * 4. Built-in Always-Online Hi-Res Open Radio Stations (so Home is never empty)
 */
class OpenMusicStreamRepository {

    companion object {
        private const val USER_AGENT = "BindasMusic/1.3.0 (Android; OpenSource; BhupatiSahu)"
        private val RADIO_MIRRORS = listOf(
            "https://de1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info",
            "https://at1.api.radio-browser.info",
            "https://fi1.api.radio-browser.info"
        )
    }

    @Volatile
    private var cachedAudiusHost: String? = null

    /**
     * Always-online, ad-free, high-quality public open streams so Home loads instantaneously.
     */
    fun builtInHiResStations(): List<AudioTrackItem> = listOf(
        AudioTrackItem(
            id = "builtin_rp_flac",
            title = "Radio Paradise · Main Mix (Lossless FLAC)",
            artist = "Ad-Free Listener-Supported Hi-Res",
            album = "Hi-Res FLAC Radio",
            durationMs = 0L,
            uri = Uri.parse("https://stream.radioparadise.com/flac"),
            source = SourcePlatform.OPEN_RADIO,
            sampleRateHz = 44100,
            bitrateKbps = 1411,
            mimeType = "audio/flac",
            folderName = "Open Radio"
        ),
        AudioTrackItem(
            id = "builtin_rp_mellow",
            title = "Radio Paradise · Mellow Mix (FLAC)",
            artist = "Ad-Free Acoustic & Chill",
            album = "Hi-Res FLAC Radio",
            durationMs = 0L,
            uri = Uri.parse("https://stream.radioparadise.com/mellow-flac"),
            source = SourcePlatform.OPEN_RADIO,
            sampleRateHz = 44100,
            bitrateKbps = 1411,
            mimeType = "audio/flac",
            folderName = "Open Radio"
        ),
        AudioTrackItem(
            id = "builtin_rp_world",
            title = "Radio Paradise · Global Mix (FLAC)",
            artist = "World & Fusion · Ad-Free",
            album = "Hi-Res FLAC Radio",
            durationMs = 0L,
            uri = Uri.parse("https://stream.radioparadise.com/global-flac"),
            source = SourcePlatform.OPEN_RADIO,
            sampleRateHz = 44100,
            bitrateKbps = 1411,
            mimeType = "audio/flac",
            folderName = "Open Radio"
        ),
        AudioTrackItem(
            id = "builtin_somafm_groove",
            title = "SomaFM · Groove Salad (Ambient & Chill)",
            artist = "Ad-Free Open Radio",
            album = "SomaFM",
            durationMs = 0L,
            uri = Uri.parse("https://ice2.somafm.com/groovesalad-256-mp3"),
            source = SourcePlatform.OPEN_RADIO,
            sampleRateHz = 48000,
            bitrateKbps = 256,
            mimeType = "audio/mpeg",
            folderName = "Open Radio"
        ),
        AudioTrackItem(
            id = "builtin_somafm_lush",
            title = "SomaFM · Lush (Vocals & Electronica)",
            artist = "Ad-Free Open Radio",
            album = "SomaFM",
            durationMs = 0L,
            uri = Uri.parse("https://ice2.somafm.com/lush-128-mp3"),
            source = SourcePlatform.OPEN_RADIO,
            sampleRateHz = 44100,
            bitrateKbps = 128,
            mimeType = "audio/mpeg",
            folderName = "Open Radio"
        ),
        AudioTrackItem(
            id = "builtin_nightride",
            title = "Nightride FM · Synthwave (320 kbps)",
            artist = "Ad-Free Retrowave",
            album = "Nightride FM",
            durationMs = 0L,
            uri = Uri.parse("https://stream.nightride.fm/nightride.mp3"),
            source = SourcePlatform.OPEN_RADIO,
            sampleRateHz = 48000,
            bitrateKbps = 320,
            mimeType = "audio/mpeg",
            folderName = "Open Radio"
        )
    )

    private fun httpGet(urlString: String): String? {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 11000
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

    /**
     * Unified Home Feed: loads live India/Bollywood radio, Audius trending, and built-in FLAC streams in parallel.
     */
    suspend fun fetchHomeFeed(mood: String = "featured"): List<AudioTrackItem> = coroutineScope {
        when (mood) {
            "devotional" -> {
                val archive = async { searchArchiveAudio("bhajan mantra stotra karpura gouram") }
                val radio = async { fetchOpenRadioFeatured("devotional") }
                (archive.await() + radio.await()).ifEmpty { builtInHiResStations() }
            }
            "bollywood" -> {
                val radio = async { fetchOpenRadioFeatured("bollywood") }
                val india = async { fetchOpenRadioFeatured("india") }
                (radio.await() + india.await()).distinctBy { it.id }.ifEmpty { builtInHiResStations() }
            }
            "flac" -> {
                val radio = async { fetchOpenRadioFeatured("flac") }
                val archive = async { searchArchiveAudio("flac lossless instrumental") }
                (builtInHiResStations().filter { it.isHiRes } + radio.await() + archive.await()).distinctBy { it.id }
            }
            "lofi" -> {
                val radio = async { fetchOpenRadioFeatured("lofi") }
                val audius = async { searchAudius("lofi chill") }
                (radio.await() + audius.await() + builtInHiResStations()).distinctBy { it.id }
            }
            else -> {
                val radioIndia = async { fetchOpenRadioFeatured("india") }
                val audiusTrending = async { fetchAudiusTrending() }
                val archiveFeatured = async { searchArchiveAudio("indian classical instrumental") }
                val merged = mutableListOf<AudioTrackItem>()
                merged.addAll(builtInHiResStations())
                merged.addAll(radioIndia.await().take(10))
                merged.addAll(audiusTrending.await().take(12))
                merged.addAll(archiveFeatured.await().take(8))
                merged.distinctBy { it.id }
            }
        }
    }

    /**
     * Musify-inspired unified search across Internet Archive + Open Radio + Audius in parallel.
     */
    suspend fun searchAllOpenSources(query: String): List<AudioTrackItem> = coroutineScope {
        val q = query.trim()
        if (q.isBlank()) return@coroutineScope fetchHomeFeed("featured")

        val archiveJob = async { searchArchiveAudio(q) }
        val radioJob = async { searchOpenRadio(q) }
        val audiusJob = async { searchAudius(q) }

        val merged = mutableListOf<AudioTrackItem>()
        merged.addAll(archiveJob.await())
        merged.addAll(audiusJob.await())
        merged.addAll(radioJob.await())
        merged.distinctBy { it.id }
    }

    // -----------------------------------------------------------------------
    // 1. AUDIUS — Dynamic Discovery Node Resolution + Search/Trending
    // -----------------------------------------------------------------------
    private fun resolveAudiusHost(): String {
        cachedAudiusHost?.let { return it }
        val body = httpGet("https://api.audius.co")
        if (!body.isNullOrBlank()) {
            runCatching {
                val arr = JSONObject(body).optJSONArray("data")
                if (arr != null && arr.length() > 0) {
                    val host = arr.optString(0).trimEnd('/')
                    if (host.startsWith("http")) {
                        cachedAudiusHost = host
                        return host
                    }
                }
            }
        }
        return "https://discoveryprovider.audius.co"
    }

    suspend fun fetchAudiusTrending(): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val host = resolveAudiusHost()
        val body = httpGet("$host/v1/tracks/trending?app_name=BindasMusic")
            ?: httpGet("https://discoveryprovider2.audius.co/v1/tracks/trending?app_name=BindasMusic")
            ?: return@withContext emptyList()
        parseAudiusTracks(body, host)
    }

    suspend fun searchAudius(query: String): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext fetchAudiusTrending()
        val host = resolveAudiusHost()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val body = httpGet("$host/v1/tracks/search?query=$encoded&app_name=BindasMusic")
            ?: httpGet("https://discoveryprovider2.audius.co/v1/tracks/search?query=$encoded&app_name=BindasMusic")
            ?: return@withContext emptyList()
        parseAudiusTracks(body, host)
    }

    private fun parseAudiusTracks(body: String, host: String): List<AudioTrackItem> {
        val list = mutableListOf<AudioTrackItem>()
        runCatching {
            val data = JSONObject(body).optJSONArray("data") ?: return@runCatching
            for (i in 0 until data.length().coerceAtMost(25)) {
                val item = data.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                val title = item.optString("title", "Untitled")
                val artist = item.optJSONObject("user")?.optString("name").orEmpty().ifBlank { "Audius Artist" }
                val genre = item.optString("genre", "Audius").ifBlank { "Audius" }
                val durationSec = item.optLong("duration", 0L)
                val artworkObj = item.optJSONObject("artwork")
                val artUrl = artworkObj?.optString("480x480")?.takeIf { it.isNotBlank() }
                    ?: artworkObj?.optString("150x150")?.takeIf { it.isNotBlank() }
                val streamUri = Uri.parse("$host/v1/tracks/$id/stream?app_name=BindasMusic")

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
    // 2. RADIO BROWSER — 45,000+ Live Stations with Multi-Mirror Failover
    // -----------------------------------------------------------------------
    suspend fun fetchOpenRadioFeatured(tagOrMood: String = "india"): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val path = when (tagOrMood.lowercase()) {
            "flac" -> "/json/stations/search?codec=FLAC&hidebroken=true&order=clickcount&reverse=true&limit=25"
            "bollywood" -> "/json/stations/search?tag=bollywood&hidebroken=true&order=clickcount&reverse=true&limit=25"
            "hindi" -> "/json/stations/search?tag=hindi&hidebroken=true&order=clickcount&reverse=true&limit=25"
            "devotional" -> "/json/stations/search?tag=devotional&hidebroken=true&order=clickcount&reverse=true&limit=25"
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
        val path = "/json/stations/search?name=$encoded&hidebroken=true&order=clickcount&reverse=true&limit=20"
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
            for (i in 0 until arr.length().coerceAtMost(25)) {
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
    // 3. INTERNET ARCHIVE — Full Public Audio Catalog (Devotional, World, FLAC)
    // -----------------------------------------------------------------------
    suspend fun searchArchiveAudio(query: String): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val term = query.trim().ifBlank { "indian classical music" }
        val q = URLEncoder.encode("($term) AND mediatype:audio", "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier,title,creator&sort[]=downloads+desc&rows=20&page=1&output=json"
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
                        album = "Internet Archive Audio",
                        durationMs = 0L,
                        uri = Uri.parse("https://archive.org/details/$id"),
                        artworkUri = Uri.parse("https://archive.org/services/img/$id"),
                        source = SourcePlatform.ARCHIVE_AUDIO,
                        sampleRateHz = 48000,
                        bitrateKbps = 320,
                        mimeType = "audio/mpeg",
                        folderName = "Archive Audio",
                        archiveIdentifier = id
                    )
                )
            }
        }
        list
    }

    suspend fun resolveArchiveAudioTrack(track: AudioTrackItem): AudioTrackItem = withContext(Dispatchers.IO) {
        val identifier = track.archiveIdentifier ?: return@withContext track
        val body = httpGet("https://archive.org/metadata/$identifier") ?: return@withContext track

        runCatching {
            val files = JSONObject(body).optJSONArray("files") ?: return@withContext track
            var flacFile: String? = null
            var mp3File: String? = null
            var m4aFile: String? = null
            var oggFile: String? = null

            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name")
                if (name.isBlank()) continue
                val lower = name.lowercase()
                when {
                    lower.endsWith(".flac") && flacFile == null -> flacFile = name
                    lower.endsWith(".mp3") && mp3File == null -> mp3File = name
                    lower.endsWith(".m4a") && m4aFile == null -> m4aFile = name
                    lower.endsWith(".ogg") && oggFile == null -> oggFile = name
                }
            }

            val chosen = flacFile ?: mp3File ?: m4aFile ?: oggFile ?: return@withContext track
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
