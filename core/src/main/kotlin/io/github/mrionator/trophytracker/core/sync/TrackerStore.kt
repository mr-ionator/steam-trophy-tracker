package io.github.mrionator.trophytracker.core.sync

import io.github.mrionator.trophytracker.core.model.Achievement
import io.github.mrionator.trophytracker.core.model.Game

/** Local persistence the sync engine needs. The Android app implements it with Room. */
interface TrackerStore {
    /** Adds or updates games. Implementations keep the newer of the stored and incoming [Game.lastPlayedAt]. */
    suspend fun upsertGames(games: List<Game>)
    suspend fun achievementsFor(appId: Long): List<Achievement>
    suspend fun replaceAchievements(appId: Long, achievements: List<Achievement>, syncedAt: Long)
    suspend fun markNoAchievements(appId: Long, syncedAt: Long)
    /** App ids already known to have no achievements, so sync can skip them. */
    suspend fun gamesWithoutAchievements(): Set<Long>

    /** End time of the last completed sync, or null before the first one. Epoch seconds. */
    suspend fun syncWatermark(): Long?
    suspend fun setSyncWatermark(epochSeconds: Long)
}
