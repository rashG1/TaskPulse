package com.taskpulse.app.utils

/** Display names only (issue #10). Stored values and CSV columns keep the enum names. */
fun schedulerLabel(name: String): String = when (name) {
    "ALARM_MANAGER" -> "AlarmManager"
    "WORK_MANAGER" -> "WorkManager"
    "FOREGROUND_SERVICE" -> "Foreground service"
    else -> name
}

fun conditionLabel(name: String): String = when (name) {
    "S1_ACTIVE" -> "S1 · Active"
    "S2_NATURAL_IDLE" -> "S2 · Natural idle"
    "S3_FORCED_DOZE" -> "S3 · Forced Doze"
    else -> name
}