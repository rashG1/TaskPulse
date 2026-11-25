
package com.taskpulse.app.data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.taskpulse.app.core.ExperimentConfig
import com.taskpulse.app.utils.DeviceStateReader
import kotlinx.coroutines.flow.Flow

data class ExperimentStart(

    val experimentId: String,
    val t0Elapsed: Long,
    val intervalMillis: Long
)

data class ExecutionResult(
    val hasNextExecution: Boolean,
    val nextTargetIndex: Int?,
    val nextTargetTime: Long?
)

class TaskRepository(
    private val taskDao: TaskRecordDao,
    private val deviceStateReader: DeviceStateReader
) {

    companion object {
        fun create(context: Context): TaskRepository {
            return TaskRepository(
                TaskPulseDatabase.getDatabase(context).taskRecordDao(),
                DeviceStateReader(context)
            )
        }
    }

    suspend fun startExperiment(
        config: ExperimentConfig
    ): ExperimentStart {

        val experimentId = java.util.UUID.randomUUID().toString()
        val t0 = SystemClock.elapsedRealtime()
        val intervalMillis = config.intervalMinutes * 60_000L
        val durationMillis =config.durationMinutes * 60_000L
        val state = deviceStateReader.read()
        val record = TaskRecord(
            experimentId = experimentId,
            eventType = "STARTED",
            taskName = config.taskName,
            schedulerType = config.schedulerType.name,
            createdAt = System.currentTimeMillis(),
            actualAt = readable(System.currentTimeMillis()),
            t0Elapsed = t0,
            intervalMillis = intervalMillis,
            durationMillis = durationMillis,
            status="ACTIVE",
            deviceState = state,
//            phone = config.phone.name,
//            batterySetting = config.batterySetting.name,
//            repetition = config.repetition,
//            deviceSnapshot = state
            scheduledTime =t0+intervalMillis

        )

        taskDao.insertTask(record)

        return ExperimentStart(
            experimentId = experimentId,
            t0Elapsed = t0,
            intervalMillis = intervalMillis
        )
    }

    suspend fun recordExecution(
        experimentId: String,
        targetIndex: Int
    ): ExecutionResult {

        val startRecord = taskDao.getActiveExperiment(experimentId) ?: throw IllegalStateException("No active experiment")
        val actualTime = SystemClock.elapsedRealtime()
        val scheduledTime = startRecord.t0Elapsed + targetIndex * startRecord.intervalMillis
        val delay = actualTime - scheduledTime
        val now = System.currentTimeMillis()
        val state = deviceStateReader.read()
        val executionRecord = TaskRecord(
            experimentId = experimentId,
            eventType = "EXECUTED",
            taskName = startRecord.taskName,
            schedulerType = startRecord.schedulerType,
            createdAt = now,
            actualAt = readable(now),
            scheduledAt = readable(now - delay),
            t0Elapsed = startRecord.t0Elapsed,
            scheduledTime = scheduledTime,
            actualExecutionTime = actualTime,
            executionDelayMillis = delay,
//            targetIndex = targetIndex,
            intervalMillis = startRecord.intervalMillis,
            durationMillis = startRecord.durationMillis,
            deviceState = startRecord.deviceState,
//            phone = startRecord.phone,
//            batterySetting = startRecord.batterySetting,
//            repetition = startRecord.repetition,
//            deviceSnapshot = state
        )

        taskDao.insertTask(executionRecord)

        val nextIndex = targetIndex + 1
        val nextTarget:Long = startRecord.t0Elapsed + nextIndex * startRecord.intervalMillis
        val experimentEnd:Long = startRecord.t0Elapsed + startRecord.durationMillis
        val hasNext : Boolean = nextTarget <= experimentEnd

        return ExecutionResult(
            hasNextExecution = hasNext,
            nextTargetIndex = if (hasNext) nextIndex else null,
            nextTargetTime = if (hasNext) nextTarget else null
        )
    }

    suspend fun stopExperiment(experimentId: String) {

        val startRecord = taskDao.getActiveExperiment(experimentId)  ?: return

        val alreadyStopped: Boolean=taskDao.verifyLivenessOfExperiment(experimentId,"STOPPED")
        if(alreadyStopped){
             Log.d("TaskPulse","Already has stopped the event")
             return
        }
        val stopRecord = TaskRecord(
            experimentId = experimentId,
            eventType = "STOPPED",
            taskName = startRecord.taskName,
            schedulerType = startRecord.schedulerType,
            createdAt = System.currentTimeMillis(),
            t0Elapsed = startRecord.t0Elapsed,
            intervalMillis = startRecord.intervalMillis,
            durationMillis = startRecord.durationMillis,
            deviceState = startRecord.deviceState,
//            phone = startRecord.phone,
//            batterySetting = startRecord.batterySetting,
//            repetition = startRecord.repetition,
//            deviceSnapshot = deviceStateReader.read()

            scheduledTime = startRecord.scheduledTime,
            actualExecutionTime = startRecord.actualExecutionTime,
            executionDelayMillis = startRecord.executionDelayMillis,
//            batteryPercentageBefore = TODO(),
//            batteryPercentageAfter = TODO(),
//            screenState = TODO(),
//            batteryState = TODO(),
//            status = TODO()
        )

        taskDao.insertTask(stopRecord)
    }

    fun getAllExperiments(): Flow<List<TaskRecord>> {
        return taskDao.getAllTasks()
    }

    private fun readable(ms: Long): String =
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date(ms))
}
