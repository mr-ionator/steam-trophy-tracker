package io.github.mrionator.trophytracker.core.sync

import io.github.mrionator.trophytracker.core.model.Achievement
import io.github.mrionator.trophytracker.core.model.Game
import io.github.mrionator.trophytracker.core.model.NewUnlock
import io.github.mrionator.trophytracker.core.steam.PlayerGameStats
import io.github.mrionator.trophytracker.core.steam.SteamApi
import io.github.mrionator.trophytracker.core.steam.SteamApiException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.IOException

data class SyncReport(
    val newUnlocks: List<NewUnlock>,
    val gamesChecked: Int,
    val failedGames: Int,
    /** The game the player is in right now, so the caller can check again sooner. */
    val inGameAppId: Long?,
)

/**
 * Pulls achievement progress from Steam into the [TrackerStore] and reports what is new.
 *
 * Steam has no push notifications, so "automatic" sync means polling:
 * - [fullSync] walks the whole played library. It runs on first sign-in and on demand.
 * - [quickSync] runs in the background. It checks only recently played games plus the
 *   game the player is in right now, which is usually one to five API calls.
 */
class SyncEngine(
    private val steam: SteamApi,
    private val store: TrackerStore,
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
    private val parallelism: Int = 4,
) {

    suspend fun fullSync(steamId: String, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): SyncReport {
        val startedAt = clock()
        val watermark = store.syncWatermark()
        val owned = steam.getOwnedGames(steamId)
        store.upsertGames(owned)

        val known = store.gamesWithoutAchievements()
        // Unplayed games cannot have unlocks yet. They are picked up once they appear in recent games.
        val toCheck = owned.filter { it.playtimeMinutes > 0 && it.appId !in known }
            .sortedByDescending { it.lastPlayedAt }
        val report = syncGames(steamId, toCheck, watermark, refreshMetadata = true, onProgress = onProgress)
        if (report.failedGames < toCheck.size || toCheck.isEmpty()) store.setSyncWatermark(startedAt)
        return report
    }

    suspend fun quickSync(steamId: String): SyncReport {
        val startedAt = clock()
        val watermark = store.syncWatermark()
        val summary = runCatching { steam.getPlayerSummary(steamId) }.getOrNull()
        val inGame = summary?.inGameAppId
        // GetRecentlyPlayedGames has no last-played time. The game being played right now is "now";
        // the store keeps the newer of the stored and incoming times for the rest.
        val recent = steam.getRecentlyPlayedGames(steamId).map {
            if (it.game.appId == inGame) it.game.copy(lastPlayedAt = startedAt) else it.game
        }
        store.upsertGames(recent)

        val games = buildList {
            addAll(recent)
            if (inGame != null && recent.none { it.appId == inGame }) {
                add(Game(inGame, "App $inGame", null, 0, startedAt))
            }
        }
        val skip = store.gamesWithoutAchievements()
        val toCheck = games.filter { it.appId !in skip || it.appId == inGame }
        val report = syncGames(steamId, toCheck, watermark, refreshMetadata = false)
        if (report.failedGames < toCheck.size || toCheck.isEmpty()) store.setSyncWatermark(startedAt)
        return report.copy(inGameAppId = inGame)
    }

    private suspend fun syncGames(
        steamId: String,
        games: List<Game>,
        watermark: Long?,
        refreshMetadata: Boolean,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): SyncReport = coroutineScope {
        val gate = Semaphore(parallelism)
        var done = 0
        val results = games.map { game ->
            async {
                gate.withPermit {
                    val outcome = try {
                        GameOutcome.Ok(syncGame(steamId, game, watermark, refreshMetadata))
                    } catch (e: SteamApiException.NoStats) {
                        store.markNoAchievements(game.appId, clock())
                        GameOutcome.Ok(emptyList())
                    } catch (e: SteamApiException.InvalidApiKey) {
                        throw e
                    } catch (e: SteamApiException.PrivateProfile) {
                        throw e
                    } catch (e: SteamApiException) {
                        GameOutcome.Failed
                    } catch (e: IOException) {
                        GameOutcome.Failed
                    }
                    synchronized(this@SyncEngine) { onProgress(++done, games.size) }
                    outcome
                }
            }
        }.awaitAll()
        SyncReport(
            newUnlocks = results.filterIsInstance<GameOutcome.Ok>().flatMap { it.unlocks },
            gamesChecked = games.size,
            failedGames = results.count { it is GameOutcome.Failed },
            inGameAppId = null,
        )
    }

    private sealed interface GameOutcome {
        data class Ok(val unlocks: List<NewUnlock>) : GameOutcome
        data object Failed : GameOutcome
    }

    private suspend fun syncGame(
        steamId: String,
        game: Game,
        watermark: Long?,
        refreshMetadata: Boolean,
    ): List<NewUnlock> {
        val stats = steam.getPlayerAchievements(steamId, game.appId)
        if (stats.achievements.isEmpty()) {
            store.markNoAchievements(game.appId, clock())
            return emptyList()
        }
        val stored = store.achievementsFor(game.appId)
        val storedByName = stored.associateBy { it.apiName }
        // Schema calls are only needed the first time, or when a game update adds achievements.
        val needsSchema = refreshMetadata || stats.achievements.any { it.apiName !in storedByName }
        val merged = if (needsSchema) {
            mergeWithSchema(game.appId, stats)
        } else {
            mergeWithStored(stats, storedByName)
        }
        store.replaceAchievements(game.appId, merged, clock())

        val gameName = stats.gameName?.takeIf { it.isNotBlank() } ?: game.name
        return AchievementDiff.newUnlocks(stored, merged, watermark).map { NewUnlock(gameName, it) }
    }

    private suspend fun mergeWithSchema(appId: Long, stats: PlayerGameStats): List<Achievement> {
        val schema = runCatching { steam.getSchemaForGame(appId) }.getOrDefault(emptyList())
            .associateBy { it.apiName }
        val percents = runCatching { steam.getGlobalAchievementPercentages(appId) }.getOrDefault(emptyMap())
        return stats.achievements.map { p ->
            val s = schema[p.apiName]
            Achievement(
                appId = appId,
                apiName = p.apiName,
                displayName = s?.displayName ?: p.name ?: p.apiName,
                description = s?.description ?: p.description.orEmpty(),
                iconUrl = s?.iconUrl,
                iconGrayUrl = s?.iconGrayUrl,
                hidden = s?.hidden ?: false,
                unlocked = p.achieved,
                unlockTime = p.unlockTime,
                globalPercent = percents[p.apiName],
            )
        }
    }

    private fun mergeWithStored(stats: PlayerGameStats, stored: Map<String, Achievement>): List<Achievement> =
        stats.achievements.map { p ->
            val s = stored.getValue(p.apiName)
            s.copy(
                // GetPlayerAchievements reveals hidden descriptions once unlocked.
                description = p.description?.takeIf { it.isNotBlank() } ?: s.description,
                unlocked = p.achieved,
                unlockTime = p.unlockTime,
            )
        }
}

object AchievementDiff {
    /**
     * Achievements that became unlocked since the stored state.
     *
     * With no stored rows for a game (first time we see it) everything already unlocked would look new,
     * so only unlocks at or after the last sync [watermark] count. Before the very first sync
     * (no watermark) nothing is reported, which keeps the first import from sending hundreds of alerts.
     */
    fun newUnlocks(before: List<Achievement>, after: List<Achievement>, watermark: Long?): List<Achievement> {
        val wasUnlocked = before.filter { it.unlocked }.mapTo(HashSet()) { it.apiName }
        val firstSeen = before.isEmpty()
        return after.filter { a ->
            a.unlocked && a.apiName !in wasUnlocked && when {
                watermark == null -> false
                firstSeen -> (a.unlockTime ?: 0) >= watermark
                else -> true
            }
        }.sortedBy { it.unlockTime ?: Long.MAX_VALUE }
    }
}
