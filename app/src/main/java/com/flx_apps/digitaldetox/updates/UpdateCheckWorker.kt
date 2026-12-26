package com.flx_apps.digitaldetox.updates

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** The daily look for a newer release, see [UpdateChecker]. */
class UpdateCheckWorker(
    private val appContext: Context, workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        // switched off between the scheduling and now
        if (!UpdateChecker.enabled.value) return Result.success()
        val result = UpdateChecker.check()
        if (result is UpdateChecker.Result.Available) {
            UpdateChecker.notifyOnce(appContext, result.version)
        }
        // a failure waits for tomorrow: a new version is not worth a retry loop
        return Result.success()
    }
}
