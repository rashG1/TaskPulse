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

    @Query("""SELECT * FROM task_records WHERE experimentId = :experimentId AND eventType = 'STARTED' AND status = 'ACTIVE' LIMIT 1""")
    suspend fun getActiveExperiment(experimentId: String): TaskRecord?

    @Query("SELECT EXISTS(SELECT 1 FROM task_records WHERE experimentId=:experimentId AND eventType=:eventType)")
    suspend fun verifyLivenessOfExperiment(experimentId: String, eventType: String): Boolean

    // The newest experiment that has STARTED but not STOPPED (null if none)
    @Query("""
        SELECT * FROM task_records
        WHERE eventType = 'STARTED'
          AND experimentId NOT IN (SELECT experimentId FROM task_records WHERE eventType = 'STOPPED')
        ORDER BY createdAt DESC LIMIT 1
    """)
    suspend fun getRunningExperiment(): TaskRecord?

    // Same, but updates the screen automatically when rows change
    @Query("""
        SELECT * FROM task_records
        WHERE eventType = 'STARTED'
          AND experimentId NOT IN (SELECT experimentId FROM task_records WHERE eventType = 'STOPPED')
        ORDER BY createdAt DESC LIMIT 1
    """)
    fun observeRunningExperiment(): Flow<TaskRecord?>

    @Query("SELECT * FROM task_records ORDER BY createdAt ASC")
    suspend fun getAllRecords(): List<TaskRecord>

    @Query("SELECT experimentId FROM task_records WHERE eventType = 'STARTED' ORDER BY createdAt DESC LIMIT 1")
    fun observeLatestExperimentId(): Flow<String?>

    @Query("SELECT * FROM task_records WHERE experimentId = :experimentId ORDER BY createdAt ASC")
    fun observeRecordsFor(experimentId: String): Flow<List<TaskRecord>>
}