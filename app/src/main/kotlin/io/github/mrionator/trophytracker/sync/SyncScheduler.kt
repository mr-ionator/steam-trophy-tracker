package io.github.mrionator.trophytracker.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

data class SyncState(val running: Boolean, val full: Boolean, val done: Int, val total: Int)

/**
 * Schedules background sync with WorkManager.
 *
 * - A periodic job runs every N minutes (15 minimum, WorkManager's floor) when there is a network.
 * - While Steam says the player is in a game, each run books one extra check a few minutes later,
 *   so unlocks show up faster during play and polling slows back down afterwards.
 * - "Sync now" runs a one-off job immediately.
 * Android may still delay jobs in Doze or battery saver; that is the price of not running a
 * foreground service all day.
 */
class SyncScheduler(context: Context) {
    private val work = WorkManager.getInstance(context)

    private val networkConstraint = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun schedulePeriodic(intervalMinutes: Int) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(intervalMinutes.toLong(), TimeUnit.MINUTES)
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()
        work.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun syncNow(full: Boolean) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(networkConstraint)
            .setInputData(workDataOf(SyncWorker.KEY_FULL to full))
            .addTag(TAG)
            .build()
        // A full sync replaces a pending quick one; a quick one never interrupts a running full sync.
        work.enqueueUniqueWork(NOW, if (full) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }

    /** Books one follow-up check while the player is in game, never more than one waiting at a time. */
    suspend fun scheduleLiveFollowUp() {
        val waiting = work.getWorkInfosForUniqueWorkFlow(LIVE).first().any { it.state == WorkInfo.State.ENQUEUED }
        if (waiting) return
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(networkConstraint)
            .setInitialDelay(LIVE_DELAY_MINUTES, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()
        work.enqueueUniqueWork(LIVE, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    fun cancelAll() {
        work.cancelAllWorkByTag(TAG)
    }

    val state: Flow<SyncState> = work.getWorkInfosForUniqueWorkFlow(NOW).map { infos ->
        val running = infos.firstOrNull { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
        if (running == null) {
            SyncState(running = false, full = false, done = 0, total = 0)
        } else {
            SyncState(
                running = true,
                full = running.progress.getBoolean(SyncWorker.KEY_FULL, false),
                done = running.progress.getInt(SyncWorker.KEY_DONE, 0),
                total = running.progress.getInt(SyncWorker.KEY_TOTAL, 0),
            )
        }
    }

    companion object {
        private const val TAG = "trophy-sync"
        private const val PERIODIC = "sync-periodic"
        private const val NOW = "sync-now"
        private const val LIVE = "sync-live"
        const val LIVE_DELAY_MINUTES = 3L
    }
}
