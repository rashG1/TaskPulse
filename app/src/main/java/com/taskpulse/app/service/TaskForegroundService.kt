package com.taskpulse.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.taskpulse.app.data.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class TaskForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "taskpulse_foreground_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.taskpulse.app.START_FOREGROUND"
        const val ACTION_STOP = "com.taskpulse.app.STOP_FOREGROUND"
        const val EXTRA_EXPERIMENT_ID = "experiment_id"
        const val EXTRA_T0 = "t0_elapsed"
        const val EXTRA_INTERVAL = "interval_millis"
        const val EXTRA_DURATION = "duration_millis"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var executionJob: Job? = null
    private lateinit var repository: TaskRepository

    override fun onCreate() {
        super.onCreate()
        repository = TaskRepository.create(applicationContext)
        createNotificationChannel()
        Log.d("TaskPulse", "Foreground service created")
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForeground(
                    NOTIFICATION_ID,
                    createNotification()
                )
                val experimentId = intent.getStringExtra(EXTRA_EXPERIMENT_ID)
                val t0Elapsed = intent.getLongExtra(EXTRA_T0, -1L)
                val intervalMillis = intent.getLongExtra(EXTRA_INTERVAL, -1L)
                val durationMillis = intent.getLongExtra(EXTRA_DURATION, -1L)
                if (
                    experimentId == null ||
                    t0Elapsed < 0 ||
                    intervalMillis <= 0 ||
                    durationMillis <= 0
                ) {
                    Log.e("TaskPulse", "Invalid experiment information")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                    return START_NOT_STICKY
                }
                executionJob?.cancel()
                executionJob = serviceScope.launch {
                    runExperiment(
                        experimentId,
                        t0Elapsed,
                        intervalMillis,
                        durationMillis
                    )
                }
                Log.d("TaskPulse", "Foreground experiment started")
            }
            ACTION_STOP -> {
                executionJob?.cancel()
                val experimentId =
                    intent.getStringExtra(EXTRA_EXPERIMENT_ID)
                serviceScope.launch {
                    if (experimentId != null) {
                        repository.stopExperiment(experimentId)
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun runExperiment(
        experimentId: String,
        t0Elapsed: Long,
        intervalMillis: Long,
        durationMillis: Long
    ) {
        val experimentEnd = t0Elapsed + durationMillis
        val observationEnd = experimentEnd + intervalMillis
        var targetIndex = 1
        try {
            while (true) {
                val targetTime =
                    t0Elapsed + targetIndex * intervalMillis
                if (targetTime >= observationEnd) {
                    break
                }
                val currentTime = SystemClock.elapsedRealtime()
                val waitTime = targetTime - currentTime
                if (waitTime > 0) {
                    delay(waitTime)
                }
                val actualTime = SystemClock.elapsedRealtime()
                if (actualTime >= observationEnd) {
                    break
                }
                val slotIndex =
                    ((actualTime - t0Elapsed) / intervalMillis).toInt()
                Log.d(
                    "TaskPulse",
                    "Execution at $actualTime, target slot $slotIndex"
                )
                repository.recordExecution(
                    experimentId,
                    targetIndex
                )
                targetIndex = slotIndex + 1
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("TaskPulse", "Foreground execution failed", e)
        } finally {
            repository.stopExperiment(experimentId)
            Log.d("TaskPulse", "Foreground experiment completed")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "TaskPulse Experiment",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description =
                    "Shows when a TaskPulse experiment is running"
            }
            val notificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE)
                        as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("TaskPulse experiment running")
            .setContentText("Monitoring background task execution")
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        executionJob?.cancel()
        serviceScope.cancel()
        Log.d("TaskPulse", "Foreground service destroyed")
        super.onDestroy()
    }
}
