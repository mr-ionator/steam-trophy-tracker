package io.github.mrionator.trophytracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.mrionator.trophytracker.ui.OpenTarget
import io.github.mrionator.trophytracker.ui.TrackerRoot
import io.github.mrionator.trophytracker.ui.theme.TrophyTrackerTheme

class MainActivity : ComponentActivity() {
    private var openTarget by mutableStateOf<OpenTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openTarget = intent.toTarget()
        setContent {
            TrophyTrackerTheme {
                TrackerRoot(container, openTarget, onTargetHandled = { openTarget = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.toTarget()?.let { openTarget = it }
    }

    private fun Intent.toTarget(): OpenTarget? {
        val appId = getLongExtra(EXTRA_APP_ID, -1)
        val apiName = getStringExtra(EXTRA_API_NAME)
        return if (appId > 0 && apiName != null) OpenTarget(appId, apiName) else null
    }

    companion object {
        const val EXTRA_APP_ID = "app_id"
        const val EXTRA_API_NAME = "api_name"
    }
}
