package io.github.mrionator.trophytracker.core.youtube

import java.io.IOException

data class Walkthrough(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String?,
    val viewCount: Long?,
    val durationSeconds: Long?,
    val publishedAt: String?,
) {
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$videoId"
}

/** A cached answer. [walkthrough] is null when the search found nothing useful. */
data class CachedWalkthrough(val walkthrough: Walkthrough?, val fetchedAt: Long)

interface WalkthroughCache {
    suspend fun get(appId: Long, apiName: String): CachedWalkthrough?
    suspend fun put(appId: Long, apiName: String, value: CachedWalkthrough)
}

sealed interface WalkthroughResult {
    data class Found(val walkthrough: Walkthrough, val fromCache: Boolean) : WalkthroughResult
    data object NotFound : WalkthroughResult
    data object NoApiKey : WalkthroughResult
    data object QuotaExceeded : WalkthroughResult
    data class Failed(val message: String) : WalkthroughResult
}

/**
 * Finds the best guide video for an achievement, at most once per achievement per [ttlSeconds].
 * Lookups happen lazily when the user opens an achievement, never during background sync,
 * so the daily YouTube quota is spent only on achievements someone actually looks at.
 */
class WalkthroughFinder(
    private val youtube: YouTubeApi,
    private val cache: WalkthroughCache,
    private val ranker: WalkthroughRanker = WalkthroughRanker(),
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
    private val ttlSeconds: Long = 30L * 24 * 3600,
    private val notFoundTtlSeconds: Long = 7L * 24 * 3600,
) {
    suspend fun find(
        appId: Long,
        apiName: String,
        gameName: String,
        achievementName: String,
        forceRefresh: Boolean = false,
    ): WalkthroughResult {
        val cached = cache.get(appId, apiName)
        if (cached != null && !forceRefresh) {
            val age = clock() - cached.fetchedAt
            val ttl = if (cached.walkthrough == null) notFoundTtlSeconds else ttlSeconds
            if (age < ttl) {
                return cached.walkthrough?.let { WalkthroughResult.Found(it, fromCache = true) }
                    ?: WalkthroughResult.NotFound
            }
        }

        return try {
            val hits = youtube.search(WalkthroughRanker.query(gameName, achievementName))
            val enriched = runCatching { youtube.withStatistics(hits) }.getOrDefault(hits)
            val best = ranker.best(gameName, achievementName, enriched)?.toWalkthrough()
            cache.put(appId, apiName, CachedWalkthrough(best, clock()))
            best?.let { WalkthroughResult.Found(it, fromCache = false) } ?: WalkthroughResult.NotFound
        } catch (e: YouTubeApiException.MissingKey) {
            WalkthroughResult.NoApiKey
        } catch (e: YouTubeApiException.QuotaExceeded) {
            staleOr(cached, WalkthroughResult.QuotaExceeded)
        } catch (e: YouTubeApiException) {
            staleOr(cached, WalkthroughResult.Failed(e.message ?: "YouTube error"))
        } catch (e: IOException) {
            staleOr(cached, WalkthroughResult.Failed("No connection"))
        }
    }

    /** An expired cached video is still better than an error. */
    private fun staleOr(cached: CachedWalkthrough?, fallback: WalkthroughResult): WalkthroughResult =
        cached?.walkthrough?.let { WalkthroughResult.Found(it, fromCache = true) } ?: fallback

    private fun VideoCandidate.toWalkthrough() = Walkthrough(
        videoId = videoId,
        title = title,
        channelTitle = channelTitle,
        thumbnailUrl = thumbnailUrl,
        viewCount = viewCount,
        durationSeconds = durationSeconds,
        publishedAt = publishedAt,
    )

    companion object {
        /** Opens YouTube's own results. Used when there is no API key or nothing matched. */
        fun searchUrl(gameName: String, achievementName: String): String =
            "https://www.youtube.com/results?search_query=" +
                java.net.URLEncoder.encode(WalkthroughRanker.query(gameName, achievementName), "UTF-8")
    }
}
