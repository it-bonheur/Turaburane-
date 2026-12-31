package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * A song/music video retrieved from YouTube Data API v3.
 */
data class YouTubeTrack(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationSec: Int = 180
)

/**
 * Selected music track with Instagram-style trim window attached to a Post, Reel, or Story.
 */
data class YouTubeTrackSelection(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val startSec: Int = 0,
    val clipSec: Int = 30
) {
    fun displayLabel(): String {
        val cleanArtist = artist.trim()
        val cleanTitle = title.trim()
        return when {
            cleanTitle.isNotBlank() && cleanArtist.isNotBlank() -> "$cleanTitle • $cleanArtist"
            cleanTitle.isNotBlank() -> cleanTitle
            else -> cleanArtist
        }.take(80)
    }
}

sealed interface YouTubeMusicResult {
    data class Success(val tracks: List<YouTubeTrack>) : YouTubeMusicResult
    data object MissingApiKey : YouTubeMusicResult
    data class Error(val message: String) : YouTubeMusicResult
}

/**
 * Real YouTube Data API v3 client using OkHttp + BuildConfig.YOUTUBE_API_KEY
 * with connection pooling and in-memory TTL caching for instant repeat browsing.
 */
object YouTubeMusicRepository {
    private const val PLACEHOLDER_KEY = "YOUR_YOUTUBE_DATA_API_V3_KEY"
    private const val BASE_URL = "https://www.googleapis.com/youtube/v3"
    private const val CACHE_TTL_MS = 10 * 60 * 1000L // 10 minutes
    private const val MAX_SEARCH_CACHE_ENTRIES = 40

    private data class CachedTracks(
        val tracks: List<YouTubeTrack>,
        val storedAtMs: Long
    ) {
        fun isFresh(): Boolean = System.currentTimeMillis() - storedAtMs < CACHE_TTL_MS
    }

    @Volatile
    private var trendingCache: CachedTracks? = null
    private val searchCache = ConcurrentHashMap<String, CachedTracks>()
    private val durationCache = ConcurrentHashMap<String, Int>()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 3, TimeUnit.MINUTES))
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun apiKey(): String {
        val raw = BuildConfig.YOUTUBE_API_KEY.trim().trim('"', '\'')
        return if (raw.isBlank() || raw == PLACEHOLDER_KEY) "" else raw
    }

    fun isConfigured(): Boolean = apiKey().isNotEmpty()

    /**
     * Fetches popular embeddable music videos for the "For you" tab (cached in memory).
     */
    suspend fun fetchTrendingMusic(maxResults: Int = 24): YouTubeMusicResult =
        withContext(Dispatchers.IO) {
            val key = apiKey()
            if (key.isEmpty()) return@withContext YouTubeMusicResult.MissingApiKey

            trendingCache?.takeIf { it.isFresh() && it.tracks.isNotEmpty() }?.let {
                return@withContext YouTubeMusicResult.Success(it.tracks)
            }

            try {
                val url = "$BASE_URL/videos".toHttpUrl().newBuilder()
                    .addQueryParameter("part", "snippet,contentDetails,status")
                    .addQueryParameter("chart", "mostPopular")
                    .addQueryParameter("videoCategoryId", "10") // Music
                    .addQueryParameter("maxResults", maxResults.coerceIn(1, 30).toString())
                    .addQueryParameter("key", key)
                    .build()

                val body = executeGet(url.toString())
                    ?: return@withContext YouTubeMusicResult.Error("Couldn't load music. Please try again.")

                val json = JSONObject(body)
                if (json.has("error")) {
                    return@withContext YouTubeMusicResult.Error(parseApiError(json))
                }
                val tracks = parseVideosResponse(json)
                if (tracks.isEmpty()) {
                    return@withContext searchMusic("top hits official audio", maxResults)
                }
                tracks.forEach { t -> durationCache[t.videoId] = t.durationSec }
                trendingCache = CachedTracks(tracks, System.currentTimeMillis())
                YouTubeMusicResult.Success(tracks)
            } catch (_: Exception) {
                YouTubeMusicResult.Error("Couldn't load music. Please try again.")
            }
        }

    /**
     * Searches embeddable music videos matching the query and caches results + durations.
     */
    suspend fun searchMusic(query: String, maxResults: Int = 20): YouTubeMusicResult =
        withContext(Dispatchers.IO) {
            val key = apiKey()
            if (key.isEmpty()) return@withContext YouTubeMusicResult.MissingApiKey

            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext fetchTrendingMusic(maxResults)

            val cacheKey = "${trimmed.lowercase(Locale.ROOT)}|$maxResults"
            searchCache[cacheKey]?.takeIf { it.isFresh() }?.let {
                return@withContext YouTubeMusicResult.Success(it.tracks)
            }

            try {
                val searchUrl = "$BASE_URL/search".toHttpUrl().newBuilder()
                    .addQueryParameter("part", "snippet")
                    .addQueryParameter("type", "video")
                    .addQueryParameter("videoCategoryId", "10")
                    .addQueryParameter("videoEmbeddable", "true")
                    .addQueryParameter("maxResults", maxResults.coerceIn(1, 25).toString())
                    .addQueryParameter("q", trimmed)
                    .addQueryParameter("key", key)
                    .build()

                val body = executeGet(searchUrl.toString())
                    ?: return@withContext YouTubeMusicResult.Error("Couldn't load results. Please try again.")

                val json = JSONObject(body)
                if (json.has("error")) {
                    return@withContext YouTubeMusicResult.Error(parseApiError(json))
                }

                val items = json.optJSONArray("items")
                    ?: return@withContext YouTubeMusicResult.Success(emptyList())

                val rawTracks = mutableListOf<YouTubeTrack>()
                val missingDurationIds = mutableListOf<String>()
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val idObj = item.optJSONObject("id") ?: continue
                    val videoId = idObj.optString("videoId").trim()
                    if (videoId.isEmpty()) continue
                    val snippet = item.optJSONObject("snippet") ?: continue
                    val rawTitle = decodeHtmlEntities(snippet.optString("title"))
                    val channel = decodeHtmlEntities(snippet.optString("channelTitle"))
                    val thumb = pickBestThumbnail(snippet.optJSONObject("thumbnails"))
                    val (cleanTitle, cleanArtist) = cleanTrackMetadata(rawTitle, channel)
                    val cachedDur = durationCache[videoId]
                    rawTracks.add(
                        YouTubeTrack(
                            videoId = videoId,
                            title = cleanTitle,
                            artist = cleanArtist,
                            thumbnailUrl = thumb,
                            durationSec = cachedDur ?: 180
                        )
                    )
                    if (cachedDur == null) missingDurationIds.add(videoId)
                }

                if (rawTracks.isEmpty()) {
                    return@withContext YouTubeMusicResult.Success(emptyList())
                }

                val fetchedDurations = if (missingDurationIds.isNotEmpty()) {
                    fetchDurations(missingDurationIds, key)
                } else {
                    emptyMap()
                }
                fetchedDurations.forEach { (id, sec) -> durationCache[id] = sec }

                val hydrated = rawTracks.map { t ->
                    t.copy(durationSec = fetchedDurations[t.videoId] ?: durationCache[t.videoId] ?: t.durationSec)
                }
                putSearchCache(cacheKey, hydrated)
                YouTubeMusicResult.Success(hydrated)
            } catch (_: Exception) {
                YouTubeMusicResult.Error("Couldn't load results. Please try again.")
            }
        }

    private fun putSearchCache(key: String, tracks: List<YouTubeTrack>) {
        if (searchCache.size >= MAX_SEARCH_CACHE_ENTRIES) {
            val now = System.currentTimeMillis()
            searchCache.entries.removeIf { now - it.value.storedAtMs >= CACHE_TTL_MS }
            if (searchCache.size >= MAX_SEARCH_CACHE_ENTRIES) {
                val oldestKey = searchCache.minByOrNull { it.value.storedAtMs }?.key
                if (oldestKey != null) searchCache.remove(oldestKey)
            }
        }
        searchCache[key] = CachedTracks(tracks, System.currentTimeMillis())
    }

    private fun fetchDurations(videoIds: List<String>, key: String): Map<String, Int> {
        return try {
            val url = "$BASE_URL/videos".toHttpUrl().newBuilder()
                .addQueryParameter("part", "contentDetails")
                .addQueryParameter("id", videoIds.joinToString(","))
                .addQueryParameter("key", key)
                .build()
            val body = executeGet(url.toString()) ?: return emptyMap()
            val items = JSONObject(body).optJSONArray("items") ?: return emptyMap()
            buildMap {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    val iso = item.optJSONObject("contentDetails")?.optString("duration").orEmpty()
                    val sec = parseIsoDurationSec(iso)
                    if (id.isNotBlank() && sec > 0) put(id, sec)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun parseVideosResponse(json: JSONObject): List<YouTubeTrack> {
        val items = json.optJSONArray("items") ?: return emptyList()
        val list = mutableListOf<YouTubeTrack>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val videoId = item.optString("id").trim()
            if (videoId.isEmpty()) continue
            val statusObj = item.optJSONObject("status")
            if (statusObj != null && statusObj.has("embeddable") && !statusObj.optBoolean("embeddable", true)) {
                continue
            }
            val snippet = item.optJSONObject("snippet") ?: continue
            val rawTitle = decodeHtmlEntities(snippet.optString("title"))
            val channel = decodeHtmlEntities(snippet.optString("channelTitle"))
            val thumb = pickBestThumbnail(snippet.optJSONObject("thumbnails"))
            val iso = item.optJSONObject("contentDetails")?.optString("duration").orEmpty()
            val duration = parseIsoDurationSec(iso).takeIf { it > 0 } ?: 180
            val (cleanTitle, cleanArtist) = cleanTrackMetadata(rawTitle, channel)
            list.add(
                YouTubeTrack(
                    videoId = videoId,
                    title = cleanTitle,
                    artist = cleanArtist,
                    thumbnailUrl = thumb,
                    durationSec = duration
                )
            )
        }
        return list
    }

    private fun executeGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val bodyStr = resp.body?.string()
            if (!resp.isSuccessful && bodyStr.isNullOrBlank()) return null
            return bodyStr
        }
    }

    private fun parseApiError(json: JSONObject): String {
        val err = json.optJSONObject("error")
        val msg = err?.optString("message").orEmpty()
        return when {
            msg.contains("API key", ignoreCase = true) ->
                "Couldn't load music right now. Please try again later."
            msg.contains("quota", ignoreCase = true) ->
                "Something went wrong. Please try again later."
            else -> "Couldn't load music. Please try again."
        }
    }

    private fun pickBestThumbnail(thumbs: JSONObject?): String {
        if (thumbs == null) return ""
        return thumbs.optJSONObject("medium")?.optString("url")
            ?: thumbs.optJSONObject("high")?.optString("url")
            ?: thumbs.optJSONObject("default")?.optString("url")
            .orEmpty()
    }

    private fun cleanTrackMetadata(rawTitle: String, rawChannel: String): Pair<String, String> {
        val channel = rawChannel
            .replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("VEVO$", RegexOption.IGNORE_CASE), "")
            .trim()
        var title = rawTitle
            .replace(Regex("\\s*[\\[(](official\\s*(music\\s*)?(video|audio|lyric(s)?|visualizer|mv)|lyrics?|hd|4k|hq)[\\])]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        var artist = channel
        // Many YouTube music videos use "Artist - Song Title"
        val dashParts = title.split(" - ", limit = 2)
        if (dashParts.size == 2 && dashParts[0].length in 2..36 && dashParts[1].isNotBlank()) {
            artist = dashParts[0].trim()
            title = dashParts[1].trim()
        }
        return title.ifBlank { rawTitle.trim() } to artist.ifBlank { "Original audio" }
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }

    fun parseIsoDurationSec(iso: String): Int {
        if (iso.isBlank()) return 0
        val regex = Regex("PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?")
        val match = regex.matchEntire(iso.trim()) ?: return 0
        val h = match.groupValues[1].toIntOrNull() ?: 0
        val m = match.groupValues[2].toIntOrNull() ?: 0
        val s = match.groupValues[3].toIntOrNull() ?: 0
        return h * 3600 + m * 60 + s
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}
