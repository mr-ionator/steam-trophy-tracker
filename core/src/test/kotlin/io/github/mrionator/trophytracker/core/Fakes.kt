package io.github.mrionator.trophytracker.core

import io.github.mrionator.trophytracker.core.model.Achievement
import io.github.mrionator.trophytracker.core.model.Game
import io.github.mrionator.trophytracker.core.model.SteamProfile
import io.github.mrionator.trophytracker.core.steam.PlayerAchievement
import io.github.mrionator.trophytracker.core.steam.PlayerGameStats
import io.github.mrionator.trophytracker.core.steam.RecentGame
import io.github.mrionator.trophytracker.core.steam.SchemaAchievement
import io.github.mrionator.trophytracker.core.steam.SteamApi
import io.github.mrionator.trophytracker.core.steam.SteamApiException
import io.github.mrionator.trophytracker.core.sync.TrackerStore

/** A scriptable Steam: tests set games and unlocks, then call the sync engine. */
class FakeSteam : SteamApi {
    val owned = mutableListOf<Game>()
    val recent = mutableListOf<Game>()
    /** appId -> apiName -> unlock time (null = locked). Missing appId = game without stats. */
    val progress = mutableMapOf<Long, MutableMap<String, Long?>>()
    var inGame: Long? = null
    var achievementCalls = 0
    var schemaCalls = 0

    override suspend fun resolveVanityUrl(vanity: String) = "76561197960287930"
    override suspend fun getPlayerSummary(steamId: String) = SteamProfile(steamId, "Sid", null, null, true, inGame)
    override suspend fun getOwnedGames(steamId: String) = owned.toList()
    override suspend fun getRecentlyPlayedGames(steamId: String) = recent.map { RecentGame(it, 60) }

    override suspend fun getPlayerAchievements(steamId: String, appId: Long): PlayerGameStats {
        achievementCalls++
        val p = progress[appId] ?: throw SteamApiException.NoStats(appId)
        return PlayerGameStats("Game $appId", p.map { (name, t) -> PlayerAchievement(name, t != null, t, name, "") })
    }

    override suspend fun getSchemaForGame(appId: Long): List<SchemaAchievement> {
        schemaCalls++
        return progress[appId].orEmpty().keys.map {
            SchemaAchievement(it, "Display $it", "Do $it", hidden = false, iconUrl = "i/$it", iconGrayUrl = "g/$it")
        }
    }

    override suspend fun getGlobalAchievementPercentages(appId: Long) =
        progress[appId].orEmpty().keys.associateWith { 10.0 }
}

class InMemoryStore : TrackerStore {
    val games = mutableMapOf<Long, Game>()
    val achievements = mutableMapOf<Long, List<Achievement>>()
    val noAchievements = mutableSetOf<Long>()
    var watermark: Long? = null

    override suspend fun upsertGames(games: List<Game>) { games.forEach { this.games[it.appId] = it } }
    override suspend fun achievementsFor(appId: Long) = achievements[appId].orEmpty()
    override suspend fun replaceAchievements(appId: Long, achievements: List<Achievement>, syncedAt: Long) {
        this.achievements[appId] = achievements
    }
    override suspend fun markNoAchievements(appId: Long, syncedAt: Long) { noAchievements += appId }
    override suspend fun gamesWithoutAchievements() = noAchievements.toSet()
    override suspend fun syncWatermark() = watermark
    override suspend fun setSyncWatermark(epochSeconds: Long) { watermark = epochSeconds }
}

fun game(appId: Long, playtime: Int = 100, lastPlayed: Long = 1_000) = Game(appId, "Game $appId", null, playtime, lastPlayed)
