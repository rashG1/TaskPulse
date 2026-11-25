
package com.taskpulse.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.taskpulse.app.utils.DeviceStateSnapshot
import java.util.UUID

@Entity(tableName = "task_records")
data class
TaskRecord(

    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val experimentId: String,
    val eventType: String,
    val taskName: String,
    val schedulerType: String,
    val createdAt: Long,
    val t0Elapsed:Long,
    val intervalMillis:Long,
    val durationMillis:Long,
    val scheduledTime: Long,
    val actualExecutionTime: Long? = null,
    val executionDelayMillis: Long? = null,
    val batteryPercentageBefore: Int? = null,
    val batteryPercentageAfter: Int? = null,
    val screenState: String? = null,
    val batteryState: String? = null,
    val scheduledAt: String? = null,
    val actualAt: String? = null,
    val status: String = "PENDING",
    @Embedded(prefix = "device_")
    val deviceState: DeviceStateSnapshot
)
