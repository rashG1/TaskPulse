package com.taskpulse.app.core

data class ExperimentConfig(
    val schedulerType: SchedulerType,
    val condition: DeviceCondition,
    val repetition: Int,
    val intervalMinutes: Long,
    val durationMinutes: Long
)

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

data class DeviceStateSnapshot(
    val model: String,
    val sdkInt: Int,
    val batteryPercentage: Int?,
    val plugType: String?,
    val screenState: String,
    val idleMode: Boolean,
    val lightIdleMode: Boolean?,
    val standbyBucket: String?,
    val ignoringBatteryOptimizations: Boolean,
    val powerSaveMode: Boolean,
    val bootCount: Int?
)
