package io.github.mrionator.trophytracker.core

import io.github.mrionator.trophytracker.core.steam.SteamApiException
import io.github.mrionator.trophytracker.core.steam.SteamWebApi
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SteamWebApiTest {
    private val server = MockWebServer()
    private var key: String? = "test-key"
    private lateinit var api: SteamWebApi

    @BeforeTest fun setUp() {
        server.start()
        api = SteamWebApi(OkHttpClient(), { key }, server.url("/"))
    }

    @AfterTest fun tearDown() = server.close()

    private fun respond(code: Int, body: String) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    @Test fun ownedGames() = runTest {
        respond(200, """{"response":{"game_count":1,"games":[{"appid":620,"name":"Portal 2","playtime_forever":600,
            "img_icon_url":"abc","rtime_last_played":1700000000}]}}""")
        val games = api.getOwnedGames("7656")
        assertEquals("Portal 2", games.single().name)
        assertEquals(600, games.single().playtimeMinutes)
        val url = server.takeRequest().url
        assertEquals("/IPlayerService/GetOwnedGames/v1/", url.encodedPath)
        assertEquals("test-key", url.queryParameter("key"))
    }

    @Test fun privateLibraryIsEmptyResponse() = runTest {
        respond(200, """{"response":{}}""")
        assertFailsWith<SteamApiException.PrivateProfile> { api.getOwnedGames("7656") }
    }

    @Test fun missingKeyFailsWithoutCallingSteam() = runTest {
        key = " "
        assertFailsWith<SteamApiException.InvalidApiKey> { api.getOwnedGames("7656") }
        assertEquals(0, server.requestCount)
    }

    @Test fun rejectedKey() = runTest {
        respond(403, "<html>Forbidden</html>")
        assertFailsWith<SteamApiException.InvalidApiKey> { api.getOwnedGames("7656") }
    }

    @Test fun playerAchievements() = runTest {
        respond(200, """{"playerstats":{"steamID":"7656","gameName":"Portal 2","achievements":[
            {"apiname":"A","achieved":1,"unlocktime":1700000000,"name":"Wake Up","description":"Survive"},
            {"apiname":"B","achieved":0,"unlocktime":0}],"success":true}}""")
        val stats = api.getPlayerAchievements("7656", 620)
        assertEquals("Portal 2", stats.gameName)
        assertEquals(1700000000L, stats.achievements[0].unlockTime)
        assertNull(stats.achievements[1].unlockTime)
    }

    @Test fun noStatsIsDistinguishedFromPrivate() = runTest {
        respond(400, """{"playerstats":{"error":"Requested app has no stats","success":false}}""")
        assertFailsWith<SteamApiException.NoStats> { api.getPlayerAchievements("7656", 1) }
        respond(403, """{"playerstats":{"error":"Profile is not public","success":false}}""")
        assertFailsWith<SteamApiException.PrivateProfile> { api.getPlayerAchievements("7656", 1) }
    }

    @Test fun globalPercentagesAcceptStringsAndNumbers() = runTest {
        respond(200, """{"achievementpercentages":{"achievements":[{"name":"A","percent":"12.5"},{"name":"B","percent":3.25}]}}""")
        val percents = api.getGlobalAchievementPercentages(620)
        assertEquals(mapOf("A" to 12.5, "B" to 3.25), percents)
        assertNull(server.takeRequest().url.queryParameter("key"))
    }

    @Test fun summaryReportsInGame() = runTest {
        respond(200, """{"response":{"players":[{"steamid":"7656","personaname":"Sid","communityvisibilitystate":3,"gameid":"620"}]}}""")
        val profile = api.getPlayerSummary("7656")
        assertTrue(profile.isPublic)
        assertEquals(620L, profile.inGameAppId)
    }

    @Test fun vanityNoMatch() = runTest {
        respond(200, """{"response":{"success":42,"message":"No match"}}""")
        assertFailsWith<SteamApiException.ProfileNotFound> { api.resolveVanityUrl("nobody") }
    }
}
