package io.github.mrionator.trophytracker

import android.content.Context
import io.github.mrionator.trophytracker.core.steam.SteamOpenId
import io.github.mrionator.trophytracker.core.steam.SteamWebApi
import io.github.mrionator.trophytracker.core.sync.SyncEngine
import io.github.mrionator.trophytracker.core.youtube.WalkthroughFinder
import io.github.mrionator.trophytracker.core.youtube.YouTubeApi
import io.github.mrionator.trophytracker.data.TrackerRepository
import io.github.mrionator.trophytracker.data.db.RoomTrackerStore
import io.github.mrionator.trophytracker.data.db.RoomWalkthroughCache
import io.github.mrionator.trophytracker.data.db.TrackerDatabase
import io.github.mrionator.trophytracker.data.settings.SettingsRepository
import io.github.mrionator.trophytracker.sync.SyncScheduler
import io.github.mrionator.trophytracker.sync.UnlockNotifier
import io.github.mrionator.trophytracker.util.AppSignature
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Hand-written dependency wiring. Small enough that a DI framework would add more than it saves. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val settings = SettingsRepository(appContext)
    val database = TrackerDatabase.create(appContext)

    val steam = SteamWebApi(http, apiKey = { settings.current().steamApiKey })

    val openId = SteamOpenId(
        http = http,
        returnTo = BuildConfig.STEAM_OPENID_REALM.trimEnd('/') + "/trophy-tracker/openid-callback",
        realm = BuildConfig.STEAM_OPENID_REALM,
    )

    private val youTube = YouTubeApi(
        http = http,
        apiKey = { settings.current().youTubeApiKey },
        extraHeaders = { AppSignature.youTubeHeaders(appContext) },
    )

    val syncEngine = SyncEngine(steam, RoomTrackerStore(database.dao(), settings))
    val walkthroughs = WalkthroughFinder(youTube, RoomWalkthroughCache(database.dao()))
    val scheduler = SyncScheduler(appContext)
    val notifier = UnlockNotifier(appContext)

    val repository = TrackerRepository(database.dao(), settings, steam, scheduler, walkthroughs)
}
