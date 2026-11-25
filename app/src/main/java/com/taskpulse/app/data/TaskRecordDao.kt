package com.taskpulse.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskRecordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskRecord)

    @Query("SELECT * FROM task_records ORDER BY createdAt DESC")
    fun getAllTasks(): Flow<List<TaskRecord>>

    @Query("SELECT * FROM task_records WHERE id = :taskId")
    suspend fun getTaskById(taskId: String): TaskRecord?

    @Query("""SELECT * FROM task_records WHERE experimentId = :experimentId AND eventType = 'STARTED' AND status = 'ACTIVE'LIMIT 1""")
    suspend fun getActiveExperiment(experimentId: String): TaskRecord?


    @Query("SELECT EXISTS(SELECT 1 FROM task_records WHERE experimentId=:experimentId AND eventType=:eventType AND status='ACTIVE')")
    suspend fun verifyLivenessOfExperiment(experimentId: String,eventType: String): Boolean
}