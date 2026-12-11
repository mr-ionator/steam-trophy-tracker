package io.github.mrionator.trophytracker.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.github.mrionator.trophytracker.core.model.Achievement
import io.github.mrionator.trophytracker.core.model.Game
import io.github.mrionator.trophytracker.core.youtube.Walkthrough

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey val appId: Long,
    val name: String,
    val iconHash: String?,
    val playtimeMinutes: Int,
    val lastPlayedAt: Long,
    /** null until the first achievement check, false for games without achievements. */
    val hasAchievements: Boolean? = null,
    val achievementsSyncedAt: Long? = null,
) {
    fun toModel() = Game(appId, name, iconHash, playtimeMinutes, lastPlayedAt)
}

@Entity(
    tableName = "achievements",
    primaryKeys = ["appId", "apiName"],
    indices = [Index("unlockTime")],
)
data class AchievementEntity(
    val appId: Long,
    val apiName: String,
    val displayName: String,
    val description: String,
    val iconUrl: String?,
    val iconGrayUrl: String?,
    val hidden: Boolean,
    val unlocked: Boolean,
    val unlockTime: Long?,
    val globalPercent: Double?,
) {
    fun toModel() = Achievement(
        appId, apiName, displayName, description, iconUrl, iconGrayUrl, hidden, unlocked, unlockTime, globalPercent,
    )

    companion object {
        fun from(a: Achievement) = AchievementEntity(
            a.appId, a.apiName, a.displayName, a.description, a.iconUrl, a.iconGrayUrl,
            a.hidden, a.unlocked, a.unlockTime, a.globalPercent,
        )
    }
}

/** Cached YouTube lookup. [videoId] is null when the search found nothing useful. */
@Entity(tableName = "walkthroughs", primaryKeys = ["appId", "apiName"])
data class WalkthroughEntity(
    val appId: Long,
    val apiName: String,
    val videoId: String?,
    val title: String?,
    val channelTitle: String?,
    val thumbnailUrl: String?,
    val viewCount: Long?,
    val durationSeconds: Long?,
    val publishedAt: String?,
    val fetchedAt: Long,
) {
    fun toModel(): Walkthrough? = videoId?.let {
        Walkthrough(it, title.orEmpty(), channelTitle.orEmpty(), thumbnailUrl, viewCount, durationSeconds, publishedAt)
    }
}

/** A library row: a game with its achievement counts. */
data class GameProgress(
    @Embedded val game: GameEntity,
    val total: Int,
    val unlocked: Int,
    val lastUnlockAt: Long?,
) {
    val fraction: Float get() = if (total == 0) 0f else unlocked.toFloat() / total
    val isPerfect: Boolean get() = total > 0 && unlocked == total
}

data class RecentUnlock(
    @Embedded val achievement: AchievementEntity,
    val gameName: String,
)
