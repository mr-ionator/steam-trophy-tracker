package io.github.mrionator.trophytracker.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.mrionator.trophytracker.container
import io.github.mrionator.trophytracker.core.steam.SteamApiException
import java.io.IOException

/** Runs one sync pass. Quick by default; full on first sign-in, on request, or if no full sync has finished yet. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val c = applicationContext.container
        val settings = c.settings.current()
        val steamId = settings.steamId ?: return Result.success()
        val full = inputData.getBoolean(KEY_FULL, false) || settings.syncWatermark == null
        val now = System.currentTimeMillis() / 1000

        return try {
            setProgress(workDataOf(KEY_FULL to full))
            val report = if (full) {
                c.syncEngine.fullSync(steamId) { done, total ->
                    setProgressAsync(workDataOf(KEY_FULL to true, KEY_DONE to done, KEY_TOTAL to total))
                }
            } else {
                c.syncEngine.quickSync(steamId)
            }
            c.settings.recordSyncResult(now, error = null)
            if (settings.notifyUnlocks) c.notifier.notify(report.newUnlocks)
            if (report.inGameAppId != null) c.scheduler.scheduleLiveFollowUp()
            Result.success()
        } catch (e: SteamApiException.InvalidApiKey) {
            fail(e)
        } catch (e: SteamApiException.PrivateProfile) {
            fail(e)
        } catch (e: SteamApiException) {
            retryOrFail(e)
        } catch (e: IOException) {
            retryOrFail(e)
        }
    }

    /** Problems only the user can fix: record them for the UI and stop retrying. */
    private suspend fun fail(e: Exception): Result {
        applicationContext.container.settings.recordSyncResult(System.currentTimeMillis() / 1000, e.message)
        return Result.failure()
    }

    private suspend fun retryOrFail(e: Exception): Result =
        if (runAttemptCount < MAX_RETRIES) Result.retry() else fail(e)

    companion object {
        const val KEY_FULL = "full"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        private const val MAX_RETRIES = 3
    }
}
