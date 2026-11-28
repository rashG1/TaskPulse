package com.taskpulse.app.worker

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.taskpulse.app.data.TaskRepository
import com.taskpulse.app.scheduler.WorkManagerScheduler
import kotlinx.coroutines.CancellationException

/**
 * Mechanism 2 of 3: WorkManager.
 *
 * Runs once per period of a PeriodicWorkRequest (15 min). Unlike the alarm,
 * WorkManager does not tell us which target it was aiming for, so the run is
 * assigned to the most recent target at or before it (the proposal's
 * "slot" definition): slot = floor((now - t0) / interval).
 */
class TaskWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_EXPERIMENT_ID = "experiment_id"
        const val KEY_T0 = "t0_elapsed"
        const val KEY_INTERVAL = "interval_millis"
        const val KEY_DURATION = "duration_millis"
        private const val TAG = "TaskPulse"
    }

    override suspend fun doWork(): Result {
        val experimentId = inputData.getString(KEY_EXPERIMENT_ID)
        val t0Elapsed = inputData.getLong(KEY_T0, -1L)
        val intervalMillis = inputData.getLong(KEY_INTERVAL, -1L)
        val durationMillis = inputData.getLong(KEY_DURATION, -1L)

        val scheduler = WorkManagerScheduler(applicationContext)

        if (experimentId == null || t0Elapsed < 0 || intervalMillis <= 0 || durationMillis <= 0) {
            Log.e(TAG, "WorkManager: invalid experiment information, cancelling")
            scheduler.cancelWork()
            return Result.failure()
        }

        val repository = TaskRepository.create(applicationContext)
        val actualTime = SystemClock.elapsedRealtime()

        // elapsedRealtime restarts from 0 after a reboot, but WorkManager keeps
        // periodic work across reboots. A time before t0 means the phone
        // rebooted, so the t0 grid is meaningless: end the trial.
        if (actualTime < t0Elapsed) {
            Log.w(TAG, "WorkManager: device rebooted during trial, stopping")
            repository.stopExperiment(experimentId)
            scheduler.cancelWork()
            return Result.success()
        }

        // Same window as the foreground service: trial length plus one extra
        // interval of observation.
        val observationEnd = t0Elapsed + durationMillis + intervalMillis
        if (actualTime >= observationEnd) {
            Log.d(TAG, "WorkManager: observation window over, stopping")
            repository.stopExperiment(experimentId)
            scheduler.cancelWork()
            return Result.success()
        }

        // Most recent target at or before this run. A run before target 1
        // (should not happen with the initial delay) is logged against target 1,
        // so it shows up as a negative delay instead of being lost.
        val slotIndex = ((actualTime - t0Elapsed) / intervalMillis)
            .toInt()
            .coerceAtLeast(1)

        return try {
            Log.d(TAG, "WorkManager run at $actualTime, slot $slotIndex")
            repository.recordExecution(experimentId, slotIndex)
            // Never Result.retry(): a retry would add extra runs with backoff
            // timing and distort the measurements.
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            // recordExecution throws when the experiment is no longer ACTIVE
            // (e.g. stopped from the UI). Clean up so work does not keep firing.
            Log.w(TAG, "WorkManager: experiment not active, cancelling", e)
            scheduler.cancelWork()
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "WorkManager execution failed", e)
            Result.success()
        }
    }
}