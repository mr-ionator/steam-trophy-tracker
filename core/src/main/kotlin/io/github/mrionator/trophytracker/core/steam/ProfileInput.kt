package io.github.mrionator.trophytracker.core.steam

/** What the user typed to identify their Steam account. */
sealed interface ProfileInput {
    data class SteamId64(val id: String) : ProfileInput
    data class Vanity(val name: String) : ProfileInput

    companion object {
        private val STEAM_ID_64 = Regex("^7656119\\d{10}$")
        private val PROFILES_URL = Regex("steamcommunity\\.com/profiles/(\\d{17})", RegexOption.IGNORE_CASE)
        private val VANITY_URL = Regex("steamcommunity\\.com/id/([^/?#]+)", RegexOption.IGNORE_CASE)
        private val VANITY_NAME = Regex("^[A-Za-z0-9_-]{2,32}$")

        /**
         * Accepts a SteamID64, a profile URL (`/profiles/<id>` or `/id/<name>`), or a bare custom URL name.
         * Returns null when the text cannot be any of these.
         */
        fun parse(raw: String): ProfileInput? {
            val text = raw.trim()
            if (text.isEmpty()) return null
            if (STEAM_ID_64.matches(text)) return SteamId64(text)
            PROFILES_URL.find(text)?.let { match ->
                val id = match.groupValues[1]
                return if (STEAM_ID_64.matches(id)) SteamId64(id) else null
            }
            VANITY_URL.find(text)?.let { return Vanity(it.groupValues[1]) }
            if ("/" in text || "." in text) return null
            return if (VANITY_NAME.matches(text)) Vanity(text) else null
        }
    }
}

/** Turns any accepted input into a SteamID64, calling Steam only for custom URL names. */
suspend fun SteamApi.resolveSteamId(input: ProfileInput): String = when (input) {
    is ProfileInput.SteamId64 -> input.id
    is ProfileInput.Vanity -> resolveVanityUrl(input.name)
}
