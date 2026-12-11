package io.github.mrionator.trophytracker

import android.app.Application
import io.github.mrionator.trophytracker.sync.UnlockNotifier

class TrackerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        UnlockNotifier.createChannel(this)
    }
}

val android.content.Context.container: AppContainer
    get() = (applicationContext as TrackerApp).container
