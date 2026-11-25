package com.taskpulse.app.core

data class ExperimentConfig(
    val taskName: String,
    val schedulerType: SchedulerType,
    val intervalMinutes: Long,
    val durationMinutes: Long
)