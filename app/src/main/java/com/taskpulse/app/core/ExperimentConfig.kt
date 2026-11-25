package com.taskpulse.app.core

data class ExperimentConfig(
    val schedulerType: SchedulerType,
    val condition: DeviceCondition,
    val repetition: Int,
    val intervalMinutes: Long,
    val durationMinutes: Long
)