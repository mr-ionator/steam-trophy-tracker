package io.github.mrionator.trophytracker.data

import io.github.mrionator.trophytracker.core.model.SteamProfile
import io.github.mrionator.trophytracker.core.steam.ProfileInput
import io.github.mrionator.trophytracker.core.steam.SteamApi
import io.github.mrionator.trophytracker.core.steam.resolveSteamId
import io.github.mrionator.trophytracker.core.youtube.WalkthroughFinder
import io.github.mrionator.trophytracker.data.db.AchievementEntity
import io.github.mrionator.trophytracker.data.db.GameEntity
import io.github.mrionator.trophytracker.data.db.GameProgress
import io.github.mrionator.trophytracker.data.db.RecentUnlock
import io.github.mrionator.trophytracker.data.db.TrackerDao
import io.github.mrionator.trophytracker.data.settings.Settings
import io.github.mrionator.trophytracker.data.settings.SettingsRepository
import io.github.mrionator.trophytracker.sync.SyncScheduler
import kotlinx.coroutines.flow.Flow

/** What the screens use. Reads come from the local database; Steam is only touched by sync. */
class TrackerRepository(
    private val dao: TrackerDao,
    private val settingsRepository: SettingsRepository,
    private val steam: SteamApi,
    private val scheduler: SyncScheduler,
    private val walkthroughs: WalkthroughFinder,
) {
    val settings: Flow<Settings> = settingsRepository.settings
    val library: Flow<List<GameProgress>> = dao.observeLibrary()
    fun recentUnlocks(limit: Int = 20): Flow<List<RecentUnlock>> = dao.observeRecentUnlocks(limit)
    fun game(appId: Long): Flow<GameEntity?> = dao.observeGame(appId)
    fun achievements(appId: Long): Flow<List<AchievementEntity>> = dao.observeAchievements(appId)
    fun achievement(appId: Long, apiName: String): Flow<AchievementEntity?> = dao.observeAchievement(appId, apiName)

    /** Looks the profile up on Steam so a typo or a private profile is caught before saving. */
    suspend fun lookUpProfile(input: ProfileInput): SteamProfile = steam.getPlayerSummary(steam.resolveSteamId(input))

    suspend fun lookUpProfile(steamId: String): SteamProfile = steam.getPlayerSummary(steamId)

    /** Saves the account, imports the whole library once and starts background sync. */
    suspend fun signIn(profile: SteamProfile) {
        dao.clearUserData()
        settingsRepository.signIn(profile.steamId, profile.personaName, profile.avatarUrl)
        scheduler.syncNow(full = true)
        scheduler.schedulePeriodic(settingsRepository.current().syncIntervalMinutes)
    }

    suspend fun signOut() {
        scheduler.cancelAll()
        settingsRepository.signOut()
        dao.clearUserData()
    }

    suspend fun setSteamApiKey(key: String) = settingsRepository.setSteamApiKey(key)
    suspend fun setYouTubeApiKey(key: String) = settingsRepository.setYouTubeApiKey(key)
    suspend fun setNotifyUnlocks(enabled: Boolean) = settingsRepository.setNotifyUnlocks(enabled)

    suspend fun setSyncInterval(minutes: Int) {
        settingsRepository.setSyncInterval(minutes)
        if (settingsRepository.current().isSignedIn) scheduler.schedulePeriodic(minutes)
    }

    fun syncNow(full: Boolean = false) = scheduler.syncNow(full)
    val syncState = scheduler.state

    suspend fun walkthrough(appId: Long, apiName: String, gameName: String, achievementName: String, refresh: Boolean) =
        walkthroughs.find(appId, apiName, gameName, achievementName, forceRefresh = refresh)

    /** Makes sure periodic sync exists, for example after the app data was restored. Keeps an existing schedule. */
    suspend fun ensureScheduled() {
        val s = settingsRepository.current()
        if (s.isSignedIn) scheduler.schedulePeriodic(s.syncIntervalMinutes)
    }
}
