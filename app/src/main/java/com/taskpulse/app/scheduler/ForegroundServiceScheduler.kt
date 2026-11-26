package com.taskpulse.app.scheduler

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.taskpulse.app.service.TaskForegroundService

class ForegroundServiceScheduler(
    private val context: Context
) {

    fun start(
        experimentId: String,
        t0Elapsed: Long,
        intervalMillis: Long,
        durationMillis: Long
    ) {
        val intent = Intent(
            context,
            TaskForegroundService::class.java
        ).apply {
            action = TaskForegroundService.ACTION_START
            putExtra(TaskForegroundService.EXTRA_EXPERIMENT_ID, experimentId)
            putExtra(TaskForegroundService.EXTRA_T0, t0Elapsed)
            putExtra(TaskForegroundService.EXTRA_INTERVAL, intervalMillis)
            putExtra(TaskForegroundService.EXTRA_DURATION, durationMillis)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stop(experimentId: String) {
        val intent = Intent(
            context,
            TaskForegroundService::class.java
        ).apply {
            action = TaskForegroundService.ACTION_STOP
            putExtra(TaskForegroundService.EXTRA_EXPERIMENT_ID, experimentId)
        }
        context.startService(intent)
    }
}
