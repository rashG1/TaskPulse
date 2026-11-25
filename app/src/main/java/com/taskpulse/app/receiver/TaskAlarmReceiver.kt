
package com.taskpulse.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.taskpulse.app.data.TaskRepository
import com.taskpulse.app.scheduler.AlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TaskAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {
        val experimentId = intent.getStringExtra("experimentId") ?: return
        val targetIndex = intent.getIntExtra("targetIndex", -1)
        if (targetIndex < 1) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {

            val repository = TaskRepository.create(context)
            val scheduler = AlarmScheduler(context)
            try {
                Log.d(
                    "TaskPulse",
                    "Alarm triggered: execution $targetIndex"
                )
                val result = repository.recordExecution(
                    experimentId,
                    targetIndex
                )
                if (result.hasNextExecution) {
                    scheduler.schedule(
                        experimentId,
                        result.nextTargetIndex!!,
                        result.nextTargetTime!!
                    )
                    Log.d(
                        "TaskPulse",
                        "Next execution scheduled"
                    )

                } else {
//                    scheduler.cancel(experimentId)
//                    repository.stopExperiment(experimentId)
                    Log.d(
                        "TaskPulse",
                        "Experiment completed"
                    )
                }

            } catch (e: Exception) {

                Log.e(
                    "TaskPulse",
                    "Execution failed",
                    e
                )

            } finally {
                pendingResult.finish()
            }
        }
    }
}
