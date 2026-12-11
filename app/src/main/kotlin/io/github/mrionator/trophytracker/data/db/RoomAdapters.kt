package io.github.mrionator.trophytracker.data.db

import io.github.mrionator.trophytracker.core.model.Achievement
import io.github.mrionator.trophytracker.core.model.Game
import io.github.mrionator.trophytracker.core.sync.TrackerStore
import io.github.mrionator.trophytracker.core.youtube.CachedWalkthrough
import io.github.mrionator.trophytracker.core.youtube.WalkthroughCache
import io.github.mrionator.trophytracker.data.settings.SettingsRepository

/** Connects the platform-free sync engine to Room and DataStore. */
class RoomTrackerStore(
    private val dao: TrackerDao,
    private val settings: SettingsRepository,
) : TrackerStore {
    override suspend fun upsertGames(games: List<Game>) = dao.upsertGames(
        games.map { GameEntity(it.appId, it.name, it.iconHash, it.playtimeMinutes, it.lastPlayedAt) },
    )

    override suspend fun achievementsFor(appId: Long): List<Achievement> = dao.achievementsFor(appId).map { it.toModel() }

    override suspend fun replaceAchievements(appId: Long, achievements: List<Achievement>, syncedAt: Long) =
        dao.replaceAchievements(appId, achievements.map(AchievementEntity::from), syncedAt)

    override suspend fun markNoAchievements(appId: Long, syncedAt: Long) =
        dao.replaceAchievements(appId, emptyList(), syncedAt)

    override suspend fun gamesWithoutAchievements(): Set<Long> = dao.gamesWithoutAchievements().toSet()

    override suspend fun syncWatermark(): Long? = settings.current().syncWatermark

    override suspend fun setSyncWatermark(epochSeconds: Long) = settings.setSyncWatermark(epochSeconds)
}

class RoomWalkthroughCache(private val dao: TrackerDao) : WalkthroughCache {
    override suspend fun get(appId: Long, apiName: String): CachedWalkthrough? =
        dao.walkthrough(appId, apiName)?.let { CachedWalkthrough(it.toModel(), it.fetchedAt) }

    override suspend fun put(appId: Long, apiName: String, value: CachedWalkthrough) {
        val w = value.walkthrough
        dao.putWalkthrough(
            WalkthroughEntity(
                appId = appId,
                apiName = apiName,
                videoId = w?.videoId,
                title = w?.title,
                channelTitle = w?.channelTitle,
                thumbnailUrl = w?.thumbnailUrl,
                viewCount = w?.viewCount,
                durationSeconds = w?.durationSeconds,
                publishedAt = w?.publishedAt,
                fetchedAt = value.fetchedAt,
            ),
        )
    }
}
