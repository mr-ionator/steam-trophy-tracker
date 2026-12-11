package io.github.mrionator.trophytracker.core.steam

/** Failures the UI and sync worker treat differently. Plain network failures surface as IOException. */
sealed class SteamApiException(message: String) : Exception(message) {
    /** No key configured, or Steam rejected it (HTTP 401/403 without a player-stats body). */
    class InvalidApiKey : SteamApiException("The Steam Web API key is missing or was rejected.")

    /** The profile, or its "Game details" section, is not public. */
    class PrivateProfile : SteamApiException(
        "This Steam profile's game details are private. Set Profile > Privacy > Game details to Public.",
    )

    /** The game has no stats or achievements. Not an error for sync, just a fact to remember. */
    class NoStats(val appId: Long) : SteamApiException("App $appId has no achievements.")

    class ProfileNotFound(val query: String) : SteamApiException("No Steam profile matches \"$query\".")

    class RateLimited : SteamApiException("Steam is rate limiting requests. Try again in a few minutes.")

    class Http(val code: Int) : SteamApiException("Steam returned HTTP $code.")
}
