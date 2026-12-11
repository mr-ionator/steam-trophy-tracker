package io.github.mrionator.trophytracker.core.youtube

import io.github.mrionator.trophytracker.core.net.HttpResult
import io.github.mrionator.trophytracker.core.net.fetch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** A search hit merged with its statistics. */
data class VideoCandidate(
    val videoId: String,
    val title: String,
    val description: String,
    val channelTitle: String,
    val thumbnailUrl: String?,
    val publishedAt: String?,
    /** Position in YouTube's own relevance order, from 0. */
    val searchRank: Int,
    val viewCount: Long? = null,
    val likeCount: Long? = null,
    val durationSeconds: Long? = null,
)

sealed class YouTubeApiException(message: String) : Exception(message) {
    class MissingKey : YouTubeApiException("No YouTube Data API key is configured.")
    class InvalidKey : YouTubeApiException("The YouTube Data API key was rejected.")
    class QuotaExceeded : YouTubeApiException("The daily YouTube quota is used up. Try again tomorrow.")
    class Http(val code: Int) : YouTubeApiException("YouTube returned HTTP $code.")
}

/**
 * YouTube Data API v3. A search costs 100 quota units and a videos lookup costs 1, against a
 * default of 10,000 units a day per key, so a key allows about 100 fresh lookups a day.
 * That is why results are cached per achievement (see [WalkthroughFinder]).
 */
class YouTubeApi(
    private val http: OkHttpClient,
    private val apiKey: suspend () -> String?,
    /** Lets a key restricted to this Android app work: X-Android-Package and X-Android-Cert. */
    private val extraHeaders: () -> Map<String, String> = { emptyMap() },
    private val baseUrl: HttpUrl = "https://www.googleapis.com/youtube/v3/".toHttpUrl(),
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    suspend fun search(query: String, maxResults: Int = 10): List<VideoCandidate> {
        val result = get(
            "search",
            "part" to "snippet",
            "type" to "video",
            "q" to query,
            "maxResults" to maxResults.toString(),
            "order" to "relevance",
            "safeSearch" to "moderate",
        )
        val items = json.decodeFromString<SearchResponse>(result.body).items
        return items.mapIndexedNotNull { index, item ->
            val id = item.id.videoId ?: return@mapIndexedNotNull null
            VideoCandidate(
                videoId = id,
                title = item.snippet.title.decodeHtml(),
                description = item.snippet.description.decodeHtml(),
                channelTitle = item.snippet.channelTitle.decodeHtml(),
                thumbnailUrl = item.snippet.thumbnails.best(),
                publishedAt = item.snippet.publishedAt,
                searchRank = index,
            )
        }
    }

    /** Adds view counts, likes and durations. One call for up to 50 videos. */
    suspend fun withStatistics(candidates: List<VideoCandidate>): List<VideoCandidate> {
        if (candidates.isEmpty()) return candidates
        val result = get(
            "videos",
            "part" to "statistics,contentDetails",
            "id" to candidates.take(50).joinToString(",") { it.videoId },
        )
        val byId = json.decodeFromString<VideosResponse>(result.body).items.associateBy { it.id }
        return candidates.map { c ->
            val v = byId[c.videoId] ?: return@map c
            c.copy(
                viewCount = v.statistics?.viewCount?.toLongOrNull(),
                likeCount = v.statistics?.likeCount?.toLongOrNull(),
                durationSeconds = v.contentDetails?.duration?.let(::parseIsoDuration),
            )
        }
    }

    private suspend fun get(path: String, vararg params: Pair<String, String>): HttpResult {
        val key = apiKey()?.trim().orEmpty()
        if (key.isEmpty()) throw YouTubeApiException.MissingKey()
        val url = baseUrl.newBuilder().addPathSegment(path).apply {
            params.forEach { (k, v) -> addQueryParameter(k, v) }
            addQueryParameter("key", key)
        }.build()
        val request = Request.Builder().url(url).apply {
            extraHeaders().forEach { (k, v) -> header(k, v) }
        }.build()
        val result = http.fetch(request)
        if (result.code in 200..299) return result
        val reason = runCatching {
            json.decodeFromString<ErrorResponse>(result.body).error.errors.firstOrNull()?.reason
        }.getOrNull()
        throw when {
            reason == "quotaExceeded" || reason == "dailyLimitExceeded" -> YouTubeApiException.QuotaExceeded()
            reason == "keyInvalid" || result.code == 400 && result.body.contains("API_KEY_INVALID") ->
                YouTubeApiException.InvalidKey()
            result.code == 403 && reason in setOf("forbidden", "accessNotConfigured", "ipRefererBlocked") ->
                YouTubeApiException.InvalidKey()
            else -> YouTubeApiException.Http(result.code)
        }
    }

    @Serializable private data class SearchResponse(val items: List<SearchItem> = emptyList())
    @Serializable private data class SearchItem(val id: SearchId, val snippet: Snippet)
    @Serializable private data class SearchId(val videoId: String? = null)
    @Serializable private data class Snippet(
        val title: String = "",
        val description: String = "",
        val channelTitle: String = "",
        val publishedAt: String? = null,
        val thumbnails: Thumbnails = Thumbnails(),
    )
    @Serializable private data class Thumbnails(
        val high: Thumb? = null,
        val medium: Thumb? = null,
        val default: Thumb? = null,
    ) {
        fun best() = (high ?: medium ?: default)?.url
    }
    @Serializable private data class Thumb(val url: String)
    @Serializable private data class VideosResponse(val items: List<VideoItem> = emptyList())
    @Serializable private data class VideoItem(
        val id: String,
        val statistics: Statistics? = null,
        val contentDetails: ContentDetails? = null,
    )
    @Serializable private data class Statistics(val viewCount: String? = null, val likeCount: String? = null)
    @Serializable private data class ContentDetails(val duration: String? = null)
    @Serializable private data class ErrorResponse(val error: ErrorBody)
    @Serializable private data class ErrorBody(val errors: List<ErrorItem> = emptyList())
    @Serializable private data class ErrorItem(val reason: String? = null)

    companion object {
        private val DURATION = Regex("^P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?$")

        /** Parses YouTube's ISO 8601 durations such as `PT1H2M3S`. */
        fun parseIsoDuration(value: String): Long? {
            val m = DURATION.matchEntire(value) ?: return null
            val (d, h, min, s) = m.destructured
            return (d.toLongOrNull() ?: 0) * 86_400 + (h.toLongOrNull() ?: 0) * 3_600 +
                (min.toLongOrNull() ?: 0) * 60 + (s.toLongOrNull() ?: 0)
        }

        /** The search API returns HTML-escaped titles. */
        internal fun String.decodeHtml(): String = replace("&amp;", "&").replace("&quot;", "\"")
            .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
    }
}
