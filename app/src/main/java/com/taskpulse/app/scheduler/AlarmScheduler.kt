
package com.taskpulse.app.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.taskpulse.app.receiver.TaskAlarmReceiver

class AlarmScheduler(context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    fun hasExactAlarmPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    fun requestExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        }
    }


    fun schedule(
        experimentId: String,
        targetIndex: Int,
        targetTime: Long
    ) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !alarmManager.canScheduleExactAlarms()
        ) {
            throw IllegalStateException(
                "Exact alarm permission is not granted"
            )
        }

        val intent = Intent(
            appContext,
            TaskAlarmReceiver::class.java
        ).apply {
            putExtra("experimentId", experimentId)
            putExtra("targetIndex", targetIndex)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            experimentId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            targetTime,
            pendingIntent
        )
    }

    fun cancel(experimentId: String) {
        val intent = Intent(
            appContext,
            TaskAlarmReceiver::class.java
        )

        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            experimentId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}
