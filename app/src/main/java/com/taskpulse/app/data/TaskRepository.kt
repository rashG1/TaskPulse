package com.taskpulse.app.data

import android.content.Context
import com.taskpulse.app.core.ExperimentConfig
import kotlinx.coroutines.flow.Flow

class TaskRepository(
    private val taskDao: TaskRecordDao
) {
    companion object {
        fun create(context: Context): TaskRepository =
            TaskRepository(TaskPulseDatabase.getDatabase(context).taskRecordDao())
    }
    suspend fun createExperiment(config: ExperimentConfig): String {

        val currentTime = System.currentTimeMillis()

        val task = TaskRecord(
            taskName = config.taskName,
            schedulerType = config.schedulerType.name,
            createdAt = currentTime,
            scheduledTime = currentTime + 60_000L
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