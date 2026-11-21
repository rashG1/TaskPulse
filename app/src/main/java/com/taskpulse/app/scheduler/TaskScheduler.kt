package com.taskpulse.app.scheduler

interface TaskScheduler {

    fun schedule(
        taskId: String,
        scheduledTime: Long
    )

    fun cancel(taskId: String)
}