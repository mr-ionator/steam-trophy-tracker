package io.github.mrionator.trophytracker.core.steam

import io.github.mrionator.trophytracker.core.model.Game
import io.github.mrionator.trophytracker.core.model.SteamProfile
import io.github.mrionator.trophytracker.core.net.HttpResult
import io.github.mrionator.trophytracker.core.net.fetch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Player progress for one game, as returned by GetPlayerAchievements. */
data class PlayerAchievement(
    val apiName: String,
    val achieved: Boolean,
    val unlockTime: Long?,
    val name: String?,
    val description: String?,
)

data class PlayerGameStats(val gameName: String?, val achievements: List<PlayerAchievement>)

/** Static achievement metadata from GetSchemaForGame. */
data class SchemaAchievement(
    val apiName: String,
    val displayName: String,
    val description: String?,
    val hidden: Boolean,
    val iconUrl: String?,
    val iconGrayUrl: String?,
)

/** A recently played game, with the playtime of the last two weeks. */
data class RecentGame(val game: Game, val playtimeTwoWeeksMinutes: Int)

/**
 * The read-only Steam Web API calls the tracker needs (https://partner.steamgames.com/doc/webapi).
 * Every call needs a Web API key and works only for profiles whose game details are public.
 */
interface SteamApi {
    suspend fun resolveVanityUrl(vanity: String): String
    suspend fun getPlayerSummary(steamId: String): SteamProfile
    suspend fun getOwnedGames(steamId: String): List<Game>
    suspend fun getRecentlyPlayedGames(steamId: String): List<RecentGame>
    suspend fun getPlayerAchievements(steamId: String, appId: Long): PlayerGameStats
    suspend fun getSchemaForGame(appId: Long): List<SchemaAchievement>
    suspend fun getGlobalAchievementPercentages(appId: Long): Map<String, Double>
}

class SteamWebApi(
    private val http: OkHttpClient,
    private val apiKey: suspend () -> String?,
    private val baseUrl: HttpUrl = "https://api.steampowered.com/".toHttpUrl(),
    private val language: String = "english",
) : SteamApi {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    override suspend fun resolveVanityUrl(vanity: String): String {
        val result = get("ISteamUser/ResolveVanityURL/v1/", "vanityurl" to vanity)
        val body = decodeOrThrow<ResolveVanityEnvelope>(result).response
        // success: 1 = match, 42 = no match.
        return body.steamid?.takeIf { body.success == 1 } ?: throw SteamApiException.ProfileNotFound(vanity)
    }

    override suspend fun getPlayerSummary(steamId: String): SteamProfile {
        val result = get("ISteamUser/GetPlayerSummaries/v2/", "steamids" to steamId)
        val player = decodeOrThrow<PlayerSummariesEnvelope>(result).response.players.firstOrNull()
            ?: throw SteamApiException.ProfileNotFound(steamId)
        return SteamProfile(
            steamId = player.steamid,
            personaName = player.personaname,
            avatarUrl = player.avatarfull,
            profileUrl = player.profileurl,
            // 3 = public. Anything else hides game data from the API.
            isPublic = player.communityvisibilitystate == 3,
            inGameAppId = player.gameid?.toLongOrNull(),
        )
    }

    override suspend fun getOwnedGames(steamId: String): List<Game> {
        val result = get(
            "IPlayerService/GetOwnedGames/v1/",
            "steamid" to steamId,
            "include_appinfo" to "1",
            "include_played_free_games" to "1",
        )
        val response = decodeOrThrow<GamesEnvelope>(result).response
        // Steam answers a private library with an empty `response` object instead of an error.
        val games = response.games ?: throw SteamApiException.PrivateProfile()
        return games.map { it.toGame() }
    }

    override suspend fun getRecentlyPlayedGames(steamId: String): List<RecentGame> {
        val result = get("IPlayerService/GetRecentlyPlayedGames/v1/", "steamid" to steamId)
        val response = decodeOrThrow<GamesEnvelope>(result).response
        if (response.totalCount == null && response.games == null) throw SteamApiException.PrivateProfile()
        return response.games.orEmpty().map { RecentGame(it.toGame(), it.playtime2Weeks) }
    }

    override suspend fun getPlayerAchievements(steamId: String, appId: Long): PlayerGameStats {
        val result = get(
            "ISteamUserStats/GetPlayerAchievements/v1/",
            "steamid" to steamId,
            "appid" to appId.toString(),
            "l" to language,
        )
        // This endpoint reports "no stats" and "private" as HTTP 400/403 with a JSON body.
        val stats = runCatching { json.decodeFromString<PlayerStatsEnvelope>(result.body).playerstats }.getOrNull()
        if (stats == null) {
            throwForStatus(result.code)
            throw SteamApiException.Http(result.code)
        }
        if (!stats.success) {
            val error = stats.error.orEmpty().lowercase()
            throw when {
                "not public" in error || "private" in error -> SteamApiException.PrivateProfile()
                "no stats" in error -> SteamApiException.NoStats(appId)
                else -> SteamApiException.Http(result.code)
            }
        }
        return PlayerGameStats(
            gameName = stats.gameName,
            achievements = stats.achievements.orEmpty().map {
                PlayerAchievement(
                    apiName = it.apiname,
                    achieved = it.achieved == 1,
                    unlockTime = it.unlocktime.takeIf { t -> it.achieved == 1 && t > 0 },
                    name = it.name,
                    description = it.description,
                )
            },
        )
    }

    override suspend fun getSchemaForGame(appId: Long): List<SchemaAchievement> {
        val result = get("ISteamUserStats/GetSchemaForGame/v2/", "appid" to appId.toString(), "l" to language)
        val schema = decodeOrThrow<SchemaEnvelope>(result).game
        return schema.availableGameStats?.achievements.orEmpty().map {
            SchemaAchievement(
                apiName = it.name,
                displayName = it.displayName.ifBlank { it.name },
                description = it.description,
                hidden = it.hidden == 1,
                iconUrl = it.icon,
                iconGrayUrl = it.icongray,
            )
        }
    }

    override suspend fun getGlobalAchievementPercentages(appId: Long): Map<String, Double> {
        val result = get(
            "ISteamUserStats/GetGlobalAchievementPercentagesForApp/v2/",
            "gameid" to appId.toString(),
            requiresKey = false,
        )
        // Games without achievements answer 403/404 here; treat that as "no figures".
        if (result.code != 200) return emptyMap()
        val parsed = runCatching { json.decodeFromString<GlobalPercentagesEnvelope>(result.body) }.getOrNull()
            ?: return emptyMap()
        return parsed.achievementpercentages.achievements.mapNotNull { dto ->
            val percent = (dto.percent as? JsonPrimitive)?.content?.toDoubleOrNull() ?: return@mapNotNull null
            dto.name to percent
        }.toMap()
    }

    private suspend fun get(path: String, vararg params: Pair<String, String>, requiresKey: Boolean = true): HttpResult {
        val url = baseUrl.newBuilder().addPathSegments(path.trimEnd('/')).addPathSegment("").apply {
            if (requiresKey) {
                val key = apiKey()?.trim().orEmpty()
                if (key.isEmpty()) throw SteamApiException.InvalidApiKey()
                addQueryParameter("key", key)
            }
            params.forEach { (k, v) -> addQueryParameter(k, v) }
            addQueryParameter("format", "json")
        }.build()
        return http.fetch(Request.Builder().url(url).get().build())
    }

    private inline fun <reified T> decodeOrThrow(result: HttpResult): T {
        throwForStatus(result.code)
        if (result.code !in 200..299) throw SteamApiException.Http(result.code)
        return try {
            json.decodeFromString<T>(result.body)
        } catch (e: IllegalArgumentException) {
            throw SteamApiException.Http(result.code)
        }
    }

    private fun throwForStatus(code: Int) {
        when (code) {
            401, 403 -> throw SteamApiException.InvalidApiKey()
            429 -> throw SteamApiException.RateLimited()
        }
    }

    private fun GameDto.toGame() = Game(
        appId = appid,
        name = name.ifBlank { "App $appid" },
        iconHash = imgIconUrl,
        playtimeMinutes = playtimeForever,
        lastPlayedAt = rtimeLastPlayed,
    )
}
