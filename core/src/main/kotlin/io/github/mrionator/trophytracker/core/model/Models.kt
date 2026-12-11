package io.github.mrionator.trophytracker.core.model

/** A game in the user's Steam library. Times are Unix epoch seconds. */
data class Game(
    val appId: Long,
    val name: String,
    val iconHash: String?,
    val playtimeMinutes: Int,
    val lastPlayedAt: Long,
) {
    val iconUrl: String?
        get() = iconHash?.takeIf { it.isNotBlank() }
            ?.let { "https://media.steampowered.com/steamcommunity/public/images/apps/$appId/$it.jpg" }

    /** Wide store artwork. Not every game has it at this path, so callers should fall back to [iconUrl]. */
    val headerUrl: String
        get() = "https://cdn.cloudflare.steamstatic.com/steam/apps/$appId/header.jpg"
}

/** One achievement merged from the player's progress, the game schema and global unlock rates. */
data class Achievement(
    val appId: Long,
    val apiName: String,
    val displayName: String,
    val description: String,
    val iconUrl: String?,
    val iconGrayUrl: String?,
    val hidden: Boolean,
    val unlocked: Boolean,
    /** Epoch seconds, null while locked. */
    val unlockTime: Long?,
    /** Share of all players who have it, 0..100, null when Steam has no figure. */
    val globalPercent: Double?,
)

/** A newly detected unlock, used for notifications. */
data class NewUnlock(
    val gameName: String,
    val achievement: Achievement,
)

/** The signed-in Steam account. */
data class SteamProfile(
    val steamId: String,
    val personaName: String,
    val avatarUrl: String?,
    val profileUrl: String?,
    /** True when the profile is public. Game details can still be private separately. */
    val isPublic: Boolean,
    /** App id of the game the player is in right now, if Steam reports one. */
    val inGameAppId: Long?,
)
