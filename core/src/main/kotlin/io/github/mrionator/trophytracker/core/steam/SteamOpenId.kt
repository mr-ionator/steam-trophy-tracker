package io.github.mrionator.trophytracker.core.steam

import io.github.mrionator.trophytracker.core.net.fetch
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * "Sign in through Steam", which is OpenID 2.0 (https://steamcommunity.com/dev).
 *
 * The app opens [loginUrl] in a WebView, catches the redirect to [returnTo] before it loads,
 * and then asks Steam to confirm the signed response with [verify]. The verified result is only
 * the user's SteamID64: Steam never shares a password or token with the app.
 */
class SteamOpenId(
    private val http: OkHttpClient,
    /** Where Steam redirects after sign-in. It is intercepted, so it never needs to load. */
    val returnTo: String,
    /** The site name Steam shows on its sign-in page. Must be a prefix of [returnTo]. */
    val realm: String,
    private val endpoint: HttpUrl = "https://steamcommunity.com/openid/login".toHttpUrl(),
) {
    init {
        require(returnTo.startsWith(realm)) { "returnTo must start with realm" }
    }

    val loginUrl: String
        get() = endpoint.newBuilder()
            .addQueryParameter("openid.ns", NS)
            .addQueryParameter("openid.mode", "checkid_setup")
            .addQueryParameter("openid.return_to", returnTo)
            .addQueryParameter("openid.realm", realm)
            .addQueryParameter("openid.identity", IDENTIFIER_SELECT)
            .addQueryParameter("openid.claimed_id", IDENTIFIER_SELECT)
            .build()
            .toString()

    /** True when [url] is Steam redirecting back to us, which the WebView must intercept. */
    fun isCallback(url: String): Boolean {
        val parsed = url.toHttpUrlOrNull() ?: return false
        val expected = returnTo.toHttpUrl()
        return parsed.host == expected.host && parsed.encodedPath == expected.encodedPath
    }

    /**
     * Checks the callback with Steam and returns the SteamID64.
     * Throws [SecurityException] when the response is not a valid, Steam-signed assertion for us.
     */
    suspend fun verify(callbackUrl: String): String {
        val url = callbackUrl.toHttpUrlOrNull() ?: throw SecurityException("Malformed callback")
        val params = url.queryParameterNames
            .filter { it.startsWith("openid.") }
            .associateWith { url.queryParameter(it).orEmpty() }

        if (params["openid.mode"] != "id_res") throw SecurityException("Sign-in was cancelled")
        if (params["openid.return_to"] != returnTo) throw SecurityException("Unexpected return_to")
        if (params["openid.op_endpoint"] != endpoint.toString()) throw SecurityException("Unexpected provider")
        val steamId = extractSteamId(params["openid.claimed_id"])
            ?: throw SecurityException("Missing Steam ID")

        val form = FormBody.Builder().apply {
            params.forEach { (k, v) -> add(k, if (k == "openid.mode") "check_authentication" else v) }
        }.build()
        val result = http.fetch(Request.Builder().url(endpoint).post(form).build())
        val valid = result.code == 200 && result.body.lineSequence().any { it.trim() == "is_valid:true" }
        if (!valid) throw SecurityException("Steam did not confirm the sign-in")
        return steamId
    }

    companion object {
        private const val NS = "http://specs.openid.net/auth/2.0"
        private const val IDENTIFIER_SELECT = "http://specs.openid.net/auth/2.0/identifier_select"
        private val CLAIMED_ID = Regex("^https?://steamcommunity\\.com/openid/id/(7656119\\d{10})/?$")

        fun extractSteamId(claimedId: String?): String? =
            claimedId?.let { CLAIMED_ID.matchEntire(it)?.groupValues?.get(1) }
    }
}
