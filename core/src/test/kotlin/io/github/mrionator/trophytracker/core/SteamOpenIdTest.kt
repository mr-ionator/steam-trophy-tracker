package io.github.mrionator.trophytracker.core

import io.github.mrionator.trophytracker.core.steam.SteamOpenId
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SteamOpenIdTest {
    private val server = MockWebServer()
    private lateinit var openId: SteamOpenId
    private val returnTo = "https://example.github.io/app/openid"

    @BeforeTest fun setUp() {
        server.start()
        openId = SteamOpenId(OkHttpClient(), returnTo, "https://example.github.io/", server.url("/openid/login"))
    }

    @AfterTest fun tearDown() = server.close()

    private fun callback(claimed: String = "https://steamcommunity.com/openid/id/76561197960287930") =
        returnTo.toHttpUrl().newBuilder()
            .addQueryParameter("openid.ns", "http://specs.openid.net/auth/2.0")
            .addQueryParameter("openid.mode", "id_res")
            .addQueryParameter("openid.op_endpoint", server.url("/openid/login").toString())
            .addQueryParameter("openid.claimed_id", claimed)
            .addQueryParameter("openid.identity", claimed)
            .addQueryParameter("openid.return_to", returnTo)
            .addQueryParameter("openid.sig", "abc")
            .build().toString()

    @Test fun loginUrlCarriesReturnTo() {
        val url = openId.loginUrl.toHttpUrl()
        assertEquals("checkid_setup", url.queryParameter("openid.mode"))
        assertEquals(returnTo, url.queryParameter("openid.return_to"))
        assertTrue(openId.isCallback(callback()))
        assertTrue(!openId.isCallback("https://steamcommunity.com/login"))
    }

    @Test fun verifiesWithSteam() = runTest {
        server.enqueue(MockResponse.Builder().body("ns:http://specs.openid.net/auth/2.0\nis_valid:true\n").build())
        assertEquals("76561197960287930", openId.verify(callback()))
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertTrue(request.body!!.utf8().contains("openid.mode=check_authentication"))
    }

    @Test fun rejectsWhenSteamSaysInvalid() = runTest {
        server.enqueue(MockResponse.Builder().body("ns:http://specs.openid.net/auth/2.0\nis_valid:false\n").build())
        assertFailsWith<SecurityException> { openId.verify(callback()) }
    }

    @Test fun rejectsForeignClaimedId() = runTest {
        assertFailsWith<SecurityException> { openId.verify(callback("https://evil.example/openid/id/76561197960287930")) }
    }

    @Test fun extractsId() {
        assertEquals("76561197960287930", SteamOpenId.extractSteamId("https://steamcommunity.com/openid/id/76561197960287930"))
        assertNull(SteamOpenId.extractSteamId("https://steamcommunity.com/openid/id/123"))
    }
}
