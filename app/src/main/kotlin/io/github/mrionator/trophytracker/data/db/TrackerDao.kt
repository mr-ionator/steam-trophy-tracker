package io.github.mrionator.trophytracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class TrackerDao {

    @Query(
        """
        SELECT g.*, COUNT(a.apiName) AS total, COALESCE(SUM(a.unlocked), 0) AS unlocked,
               MAX(a.unlockTime) AS lastUnlockAt
        FROM games g JOIN achievements a ON a.appId = g.appId
        GROUP BY g.appId
        """,
    )
    abstract fun observeLibrary(): Flow<List<GameProgress>>

    @Query("SELECT * FROM games WHERE appId = :appId")
    abstract fun observeGame(appId: Long): Flow<GameEntity?>

    @Query("SELECT * FROM achievements WHERE appId = :appId")
    abstract fun observeAchievements(appId: Long): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements WHERE appId = :appId AND apiName = :apiName")
    abstract fun observeAchievement(appId: Long, apiName: String): Flow<AchievementEntity?>

    @Query(
        """
        SELECT a.*, g.name AS gameName FROM achievements a JOIN games g ON g.appId = a.appId
        WHERE a.unlocked = 1 AND a.unlockTime IS NOT NULL
        ORDER BY a.unlockTime DESC LIMIT :limit
        """,
    )
    abstract fun observeRecentUnlocks(limit: Int): Flow<List<RecentUnlock>>

    @Query("SELECT * FROM achievements WHERE appId = :appId")
    abstract suspend fun achievementsFor(appId: Long): List<AchievementEntity>

    @Query("SELECT appId FROM games WHERE hasAchievements = 0")
    abstract suspend fun gamesWithoutAchievements(): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertGamesIfMissing(games: List<GameEntity>)

    @Query(
        """
        UPDATE games SET name = :name, iconHash = COALESCE(:iconHash, iconHash),
            playtimeMinutes = MAX(playtimeMinutes, :playtime), lastPlayedAt = MAX(lastPlayedAt, :lastPlayedAt)
        WHERE appId = :appId
        """,
    )
    protected abstract suspend fun updateGameInfo(appId: Long, name: String, iconHash: String?, playtime: Int, lastPlayedAt: Long)

    /** Inserts new games and refreshes existing ones without losing their sync state. */
    @Transaction
    open suspend fun upsertGames(games: List<GameEntity>) {
        insertGamesIfMissing(games)
        games.forEach { updateGameInfo(it.appId, it.name, it.iconHash, it.playtimeMinutes, it.lastPlayedAt) }
    }

    @Query("DELETE FROM achievements WHERE appId = :appId")
    protected abstract suspend fun deleteAchievements(appId: Long)

    @Insert
    protected abstract suspend fun insertAchievements(achievements: List<AchievementEntity>)

    @Query(
        """
        UPDATE games SET hasAchievements = :has, achievementsSyncedAt = :syncedAt,
            lastPlayedAt = MAX(lastPlayedAt, COALESCE(:latestUnlock, 0))
        WHERE appId = :appId
        """,
    )
    protected abstract suspend fun markSynced(appId: Long, has: Boolean, syncedAt: Long, latestUnlock: Long?)

    @Transaction
    open suspend fun replaceAchievements(appId: Long, achievements: List<AchievementEntity>, syncedAt: Long) {
        deleteAchievements(appId)
        insertAchievements(achievements)
        markSynced(appId, achievements.isNotEmpty(), syncedAt, achievements.mapNotNull { it.unlockTime }.maxOrNull())
    }

    @Query("SELECT * FROM walkthroughs WHERE appId = :appId AND apiName = :apiName")
    abstract suspend fun walkthrough(appId: Long, apiName: String): WalkthroughEntity?

    @Upsert
    abstract suspend fun putWalkthrough(entity: WalkthroughEntity)

    @Query("DELETE FROM games")
    protected abstract suspend fun clearGames()

    @Query("DELETE FROM achievements")
    protected abstract suspend fun clearAchievements()

    /** Removes the signed-in user's data. Walkthroughs are not personal, so they stay cached. */
    @Transaction
    open suspend fun clearUserData() {
        clearAchievements()
        clearGames()
    }
}
