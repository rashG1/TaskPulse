package com.taskpulse.app.core

enum class SchedulerType {
    ALARM_MANAGER,
    WORK_MANAGER,
    FOREGROUND_SERVICE
}

enum class DeviceCondition {
    S1_ACTIVE,
    S2_NATURAL_IDLE,
    S3_FORCED_DOZE
}
