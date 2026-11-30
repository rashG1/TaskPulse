package com.taskpulse.app.data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.taskpulse.app.core.ExecutionResult
import com.taskpulse.app.core.ExperimentConfig
import com.taskpulse.app.core.ExperimentStart
import com.taskpulse.app.utils.DeviceStateReader
import com.taskpulse.app.utils.readableTime
import kotlinx.coroutines.flow.Flow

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
        val durationMillis = config.durationMinutes * 60_000L
        val state = deviceStateReader.read()
        val record = TaskRecord(
            experimentId = experimentId,
            eventType = "STARTED",
            schedulerType = config.schedulerType.name,
            condition = config.condition.name,
            repetition = config.repetition,
            createdAt = System.currentTimeMillis(),
            actualAt = readableTime(System.currentTimeMillis()),
            t0Elapsed = t0,
            intervalMillis = intervalMillis,
            durationMillis = durationMillis,
            status = "ACTIVE",
            deviceState = state,
            scheduledTime = t0 + intervalMillis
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
            schedulerType = startRecord.schedulerType,
            condition = startRecord.condition,
            repetition = startRecord.repetition,
            createdAt = now,
            actualAt = readableTime(now),
            scheduledAt = readableTime(now - delay),
            t0Elapsed = startRecord.t0Elapsed,
            scheduledTime = scheduledTime,
            actualExecutionTime = actualTime,
            executionDelayMillis = delay,
            targetIndex = targetIndex,
            intervalMillis = startRecord.intervalMillis,
            durationMillis = startRecord.durationMillis,
            deviceState = state,
        )
        taskDao.insertTask(executionRecord)
        val nextIndex = maxOf(targetIndex + 1, ((actualTime - startRecord.t0Elapsed) / startRecord.intervalMillis + 1).toInt())
        val nextTarget: Long = startRecord.t0Elapsed + nextIndex * startRecord.intervalMillis
        val experimentEnd: Long = startRecord.t0Elapsed + startRecord.durationMillis
        val hasNext: Boolean = nextTarget <= experimentEnd
        return ExecutionResult(
            hasNextExecution = hasNext,
            nextTargetIndex = if (hasNext) nextIndex else null,
            nextTargetTime = if (hasNext) nextTarget else null
        )
    }

    suspend fun stopExperiment(experimentId: String) {
        val startRecord = taskDao.getActiveExperiment(experimentId) ?: return
        val alreadyStopped: Boolean = taskDao.verifyLivenessOfExperiment(experimentId, "STOPPED")
        if (alreadyStopped) {
            Log.d("TaskPulse", "Already has stopped the event")
            return
        }
        val stopRecord = TaskRecord(
            experimentId = experimentId,
            eventType = "STOPPED",
            schedulerType = startRecord.schedulerType,
            condition = startRecord.condition,
            repetition = startRecord.repetition,
            createdAt = System.currentTimeMillis(),
            actualAt = readableTime(System.currentTimeMillis()),
            t0Elapsed = startRecord.t0Elapsed,
            intervalMillis = startRecord.intervalMillis,
            durationMillis = startRecord.durationMillis,
            deviceState = deviceStateReader.read(),
            scheduledTime = startRecord.scheduledTime,
            actualExecutionTime = startRecord.actualExecutionTime,
            executionDelayMillis = startRecord.executionDelayMillis,
        )
        taskDao.insertTask(stopRecord)
    }

    fun getAllExperiments(): Flow<List<TaskRecord>> {
        return taskDao.getAllTasks()
    }

    suspend fun getRunningExperiment(): TaskRecord? = taskDao.getRunningExperiment()

    fun observeRunningExperiment(): Flow<TaskRecord?> = taskDao.observeRunningExperiment()

    suspend fun getAllRecords(): List<TaskRecord> = taskDao.getAllRecords()

    fun observeLatestExperimentId(): Flow<String?> = taskDao.observeLatestExperimentId()
    fun observeRecordsFor(experimentId: String): Flow<List<TaskRecord>> = taskDao.observeRecordsFor(experimentId)
}
