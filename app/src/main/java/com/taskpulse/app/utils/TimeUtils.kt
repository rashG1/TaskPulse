package com.taskpulse.app.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun readableTime(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))
