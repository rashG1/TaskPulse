package com.taskpulse.app.data

import android.content.Context
import com.taskpulse.app.core.ExperimentConfig
import kotlinx.coroutines.flow.Flow
import com.taskpulse.app.utils.DeviceStateReader
import com.taskpulse.app.utils.DeviceStateSnapshot
class TaskRepository(
    private val taskDao: TaskRecordDao,
    private val deviceStateReader: DeviceStateReader
) {
    companion object {
        fun create(context: Context): TaskRepository =
            TaskRepository(
                TaskPulseDatabase.getDatabase(context).taskRecordDao(),
                DeviceStateReader(context)
            )
    }
    suspend fun createExperiment(config: ExperimentConfig): String {

        val currentTime = System.currentTimeMillis()
        val state = deviceStateReader.read()
        val task = TaskRecord(
            taskName = config.taskName,
            schedulerType = config.schedulerType.name,
            createdAt = currentTime,
            scheduledTime = currentTime + 60_000L,
            deviceState=state
        )

        taskDao.insertTask(task)

        return task.id
    }

    fun getAllExperiments(): Flow<List<TaskRecord>> {
        return taskDao.getAllTasks()
    }

    suspend fun getExperiment(taskId: String): TaskRecord? {
        return taskDao.getTaskById(taskId)
    }
}