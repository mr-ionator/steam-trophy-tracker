package io.github.mrionator.trophytracker.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.mrionator.trophytracker.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class Settings(
    val steamId: String? = null,
    val personaName: String? = null,
    val avatarUrl: String? = null,
    /** Key the user typed. Empty means "use the key built into the app", if there is one. */
    val userSteamApiKey: String = "",
    val userYouTubeApiKey: String = "",
    val syncIntervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
    val notifyUnlocks: Boolean = true,
    val lastSyncAt: Long? = null,
    val lastSyncError: String? = null,
    val syncWatermark: Long? = null,
) {
    val isSignedIn: Boolean get() = steamId != null
    val steamApiKey: String get() = userSteamApiKey.ifBlank { BuildConfig.STEAM_API_KEY }
    val youTubeApiKey: String get() = userYouTubeApiKey.ifBlank { BuildConfig.YOUTUBE_API_KEY }

    companion object {
        /** WorkManager's minimum for periodic work. */
        const val DEFAULT_INTERVAL_MINUTES = 15
        val INTERVAL_CHOICES = listOf(15, 30, 60, 180, 360)
        val hasBuiltInSteamKey: Boolean get() = BuildConfig.STEAM_API_KEY.isNotBlank()
        val hasBuiltInYouTubeKey: Boolean get() = BuildConfig.YOUTUBE_API_KEY.isNotBlank()
    }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * App settings in DataStore. Keys entered by the user live here, in app-private storage
 * that is excluded from backups (see res/xml/backup_rules.xml).
 */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val steamId = stringPreferencesKey("steam_id")
        val personaName = stringPreferencesKey("persona_name")
        val avatarUrl = stringPreferencesKey("avatar_url")
        val steamKey = stringPreferencesKey("steam_api_key")
        val youTubeKey = stringPreferencesKey("youtube_api_key")
        val interval = intPreferencesKey("sync_interval_minutes")
        val notify = booleanPreferencesKey("notify_unlocks")
        val lastSyncAt = longPreferencesKey("last_sync_at")
        val lastSyncError = stringPreferencesKey("last_sync_error")
        val watermark = longPreferencesKey("sync_watermark")
    }

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            steamId = p[Keys.steamId],
            personaName = p[Keys.personaName],
            avatarUrl = p[Keys.avatarUrl],
            userSteamApiKey = p[Keys.steamKey].orEmpty(),
            userYouTubeApiKey = p[Keys.youTubeKey].orEmpty(),
            syncIntervalMinutes = p[Keys.interval] ?: Settings.DEFAULT_INTERVAL_MINUTES,
            notifyUnlocks = p[Keys.notify] ?: true,
            lastSyncAt = p[Keys.lastSyncAt],
            lastSyncError = p[Keys.lastSyncError],
            syncWatermark = p[Keys.watermark],
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun signIn(steamId: String, personaName: String, avatarUrl: String?) = store.edit {
        it[Keys.steamId] = steamId
        it[Keys.personaName] = personaName
        if (avatarUrl != null) it[Keys.avatarUrl] = avatarUrl else it.remove(Keys.avatarUrl)
        it.remove(Keys.watermark)
        it.remove(Keys.lastSyncAt)
        it.remove(Keys.lastSyncError)
    }

    /** Forgets the account and its sync state. API keys and preferences stay. */
    suspend fun signOut() = store.edit {
        listOf(Keys.steamId, Keys.personaName, Keys.avatarUrl, Keys.lastSyncAt, Keys.lastSyncError, Keys.watermark)
            .forEach(it::remove)
    }

    suspend fun setSteamApiKey(key: String) = store.edit { it[Keys.steamKey] = key.trim() }
    suspend fun setYouTubeApiKey(key: String) = store.edit { it[Keys.youTubeKey] = key.trim() }
    suspend fun setSyncInterval(minutes: Int) = store.edit { it[Keys.interval] = minutes }
    suspend fun setNotifyUnlocks(enabled: Boolean) = store.edit { it[Keys.notify] = enabled }
    suspend fun setSyncWatermark(epochSeconds: Long) = store.edit { it[Keys.watermark] = epochSeconds }

    suspend fun recordSyncResult(atEpochSeconds: Long, error: String?) = store.edit {
        if (error == null) {
            it[Keys.lastSyncAt] = atEpochSeconds
            it.remove(Keys.lastSyncError)
        } else {
            it[Keys.lastSyncError] = error
        }
    }
}
