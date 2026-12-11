package io.github.mrionator.trophytracker.core

import io.github.mrionator.trophytracker.core.youtube.CachedWalkthrough
import io.github.mrionator.trophytracker.core.youtube.VideoCandidate
import io.github.mrionator.trophytracker.core.youtube.WalkthroughCache
import io.github.mrionator.trophytracker.core.youtube.WalkthroughFinder
import io.github.mrionator.trophytracker.core.youtube.WalkthroughRanker
import io.github.mrionator.trophytracker.core.youtube.WalkthroughResult
import io.github.mrionator.trophytracker.core.youtube.YouTubeApi
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class WalkthroughRankerTest {
    private val ranker = WalkthroughRanker(now = { Instant.parse("2026-12-01T00:00:00Z") })

    private fun video(id: String, title: String, rank: Int, views: Long = 10_000, duration: Long = 300) =
        VideoCandidate(id, title, "", "ch", null, "2025-01-01T00:00:00Z", rank, views, views / 50, duration)

    @Test fun prefersSpecificGuideOverPopularPlaythrough() {
        val best = ranker.best(
            "Hollow Knight", "Steel Soul",
            listOf(
                video("full", "Hollow Knight - Full Game Walkthrough (No Commentary)", 0, views = 5_000_000, duration = 6 * 3600),
                video("guide", "Hollow Knight Steel Soul Achievement Guide - Tips", 1, views = 80_000, duration = 900),
            ),
        )
        assertEquals("guide", best?.videoId)
    }

    @Test fun dropsUnrelatedVideos() {
        assertNull(ranker.best("Celeste", "Farewell", listOf(video("x", "Top 10 cooking recipes", 0))))
    }

    @Test fun penalisesTrailers() {
        val best = ranker.best(
            "Portal 2", "Wake Up Call",
            listOf(
                video("trailer", "Portal 2 Wake Up Call trailer", 0),
                video("guide", "Portal 2 - Wake Up Call achievement", 1),
            ),
        )
        assertEquals("guide", best?.videoId)
    }

    @Test fun normalisesAccents() = assertEquals("pokemon e", WalkthroughRanker.normalize("Pokémon É!"))

    @Test fun isoDurations() {
        assertEquals(3723L, YouTubeApi.parseIsoDuration("PT1H2M3S"))
        assertEquals(45L, YouTubeApi.parseIsoDuration("PT45S"))
        assertEquals(86_400L, YouTubeApi.parseIsoDuration("P1D"))
        assertNull(YouTubeApi.parseIsoDuration("bogus"))
    }
}

class WalkthroughFinderTest {
    private val server = MockWebServer()
    private var key: String? = "yt-key"
    private var now = 1_000L
    private val cache = object : WalkthroughCache {
        val map = mutableMapOf<String, CachedWalkthrough>()
        override suspend fun get(appId: Long, apiName: String) = map["$appId/$apiName"]
        override suspend fun put(appId: Long, apiName: String, value: CachedWalkthrough) { map["$appId/$apiName"] = value }
    }
    private lateinit var finder: WalkthroughFinder

    @BeforeTest fun setUp() {
        server.start()
        val api = YouTubeApi(OkHttpClient(), { key }, baseUrl = server.url("/youtube/v3/"))
        finder = WalkthroughFinder(api, cache, clock = { now })
    }

    @AfterTest fun tearDown() = server.close()

    private val search = """{"items":[{"id":{"videoId":"v1"},"snippet":{"title":"Portal 2 Wake Up Call Achievement Guide",
        "description":"","channelTitle":"Guides &amp; More","publishedAt":"2024-01-01T00:00:00Z",
        "thumbnails":{"high":{"url":"https://i.ytimg.com/vi/v1/hq.jpg"}}}}]}"""
    private val videos = """{"items":[{"id":"v1","statistics":{"viewCount":"12345","likeCount":"500"},
        "contentDetails":{"duration":"PT4M10S"}}]}"""

    @Test fun findsThenServesFromCache() = runTest {
        server.enqueue(MockResponse.Builder().body(search).build())
        server.enqueue(MockResponse.Builder().body(videos).build())

        val first = finder.find(620, "WAKE", "Portal 2", "Wake Up Call")
        assertIs<WalkthroughResult.Found>(first)
        assertEquals("v1", first.walkthrough.videoId)
        assertEquals(250L, first.walkthrough.durationSeconds)
        assertEquals("Guides & More", first.walkthrough.channelTitle)
        assertEquals("/youtube/v3/search", server.takeRequest().url.encodedPath)

        now += 3600
        val second = finder.find(620, "WAKE", "Portal 2", "Wake Up Call")
        assertIs<WalkthroughResult.Found>(second)
        assertEquals(true, second.fromCache)
        assertEquals(2, server.requestCount, "second lookup must not spend quota")
    }

    @Test fun quotaErrorFallsBackToStaleCache() = runTest {
        server.enqueue(MockResponse.Builder().body(search).build())
        server.enqueue(MockResponse.Builder().body(videos).build())
        finder.find(620, "WAKE", "Portal 2", "Wake Up Call")

        now += 365L * 24 * 3600
        repeat(2) {
            server.enqueue(
                MockResponse.Builder().code(403)
                    .body("""{"error":{"errors":[{"reason":"quotaExceeded"}]}}""").build(),
            )
        }
        // Expired cache entry: the stale video beats an error.
        assertIs<WalkthroughResult.Found>(finder.find(620, "WAKE", "Portal 2", "Wake Up Call"))
        // Nothing cached: the quota error is reported.
        assertEquals(WalkthroughResult.QuotaExceeded, finder.find(620, "OTHER", "Portal 2", "Other"))
    }

    @Test fun noKey() = runTest {
        key = null
        assertEquals(WalkthroughResult.NoApiKey, finder.find(1, "A", "G", "A"))
        assertEquals(0, server.requestCount)
    }
}
