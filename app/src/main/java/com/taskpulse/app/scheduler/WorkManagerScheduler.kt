package com.taskpulse.app.scheduler

import android.content.Context
import android.os.SystemClock
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.taskpulse.app.worker.TaskWorker
import java.util.concurrent.TimeUnit

/**
 * Starts and stops the WorkManager variant of a trial.
 * Mirrors ForegroundServiceScheduler: start(...) with the experiment grid,
 * stop to cancel. Only one WorkManager trial can exist at a time (unique work).
 */
class WorkManagerScheduler(context: Context) {

    companion object {
        const val UNIQUE_WORK_NAME = "taskpulse_workmanager_trial"
        const val WORK_TAG = "taskpulse_workmanager"
    }

    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun start(
        experimentId: String,
        t0Elapsed: Long,
        intervalMillis: Long,
        durationMillis: Long
    ) {
        // Aim the first run at target 1 (t0 + interval) instead of "now".
        val initialDelay =
            (t0Elapsed + intervalMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)

        // WorkManager's minimum period is 15 minutes; shorter values are
        // silently raised to 15 min.
        val request = PeriodicWorkRequestBuilder<TaskWorker>(
            intervalMillis, TimeUnit.MILLISECONDS
        )
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    TaskWorker.KEY_EXPERIMENT_ID to experimentId,
                    TaskWorker.KEY_T0 to t0Elapsed,
                    TaskWorker.KEY_INTERVAL to intervalMillis,
                    TaskWorker.KEY_DURATION to durationMillis
                )
            )
            .addTag(WORK_TAG)
            .build()

        // A new trial replaces any leftover one, so mechanisms/trials never overlap.
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request
        )
    }

    /** Cancels the periodic work. Call repository.stopExperiment(...) as well when stopping from the UI. */
    fun cancelWork() {
        workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}