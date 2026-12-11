package io.github.mrionator.trophytracker.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.mrionator.trophytracker.MainActivity
import io.github.mrionator.trophytracker.R
import io.github.mrionator.trophytracker.core.model.NewUnlock
import io.github.mrionator.trophytracker.util.Format

/** One notification per new achievement, bundled under a summary when several arrive together. */
class UnlockNotifier(private val context: Context) {

    fun notify(unlocks: List<NewUnlock>) {
        if (unlocks.isEmpty() || !canNotify()) return
        val manager = NotificationManagerCompat.from(context)
        unlocks.takeLast(MAX_INDIVIDUAL).forEach { unlock ->
            val a = unlock.achievement
            val text = buildString {
                append(unlock.gameName)
                a.globalPercent?.let { append(" · ").append(Format.percent(it)).append(" of players") }
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_trophy)
                .setContentTitle(a.displayName)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text + "\n" + a.description))
                .setContentIntent(openIntent(a.appId, a.apiName))
                .setAutoCancel(true)
                .setGroup(GROUP)
                .setWhen((a.unlockTime ?: (System.currentTimeMillis() / 1000)) * 1000)
                .setShowWhen(true)
                .build()
            manager.notifySafely("${a.appId}/${a.apiName}".hashCode(), notification)
        }
        if (unlocks.size > 1) {
            val summary = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_trophy)
                .setContentTitle("${unlocks.size} new achievements")
                .setContentText(unlocks.map { it.gameName }.distinct().joinToString())
                .setGroup(GROUP)
                .setGroupSummary(true)
                .setAutoCancel(true)
                .setContentIntent(openIntent(null, null))
                .build()
            manager.notifySafely(SUMMARY_ID, summary)
        }
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun NotificationManagerCompat.notifySafely(id: Int, notification: android.app.Notification) {
        try {
            notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call.
        }
    }

    private fun openIntent(appId: Long?, apiName: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (appId != null && apiName != null) {
                putExtra(MainActivity.EXTRA_APP_ID, appId)
                putExtra(MainActivity.EXTRA_API_NAME, apiName)
            }
        }
        val requestCode = if (appId == null) 0 else "$appId/$apiName".hashCode()
        return PendingIntent.getActivity(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "unlocks"
        private const val GROUP = "unlocks"
        private const val SUMMARY_ID = 1
        private const val MAX_INDIVIDUAL = 8

        fun createChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_unlocks),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.channel_unlocks_description) }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
