package com.taskpulse.app.utils

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.taskpulse.app.data.TaskRecord
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exports every TaskRecord row to a CSV file (issue #5, task.md C9).
 *
 * Android 10+ (both trial phones): saved to the public Download/TaskPulse/ folder through
 * MediaStore, so the file survives "Clear data" / `adb shell pm clear` and needs no permission.
 * Android 7 to 9: saved to the app's own Download folder instead (no permission needed).
 *
 * Columns and their order match the database table, so the same analysis script reads both
 * this file and a CSV made from a database backup. Booleans are written as 1 / 0.
 */
object CsvExporter {

    private val HEADER = listOf(
        "id", "experimentId", "eventType", "schedulerType", "condition", "repetition",
        "createdAt", "t0Elapsed", "intervalMillis", "durationMillis", "targetIndex",
        "scheduledTime", "actualExecutionTime", "executionDelayMillis", "scheduledAt",
        "actualAt", "status", "device_model", "device_sdkInt", "device_batteryPercentage",
        "device_plugType", "device_screenState", "device_idleMode", "device_lightIdleMode",
        "device_standbyBucket", "device_ignoringBatteryOptimizations", "device_powerSaveMode",
        "device_bootCount"
    )

    /** Writes the CSV and returns a human-readable location for the confirmation message. */
    fun export(context: Context, records: List<TaskRecord>): String {
        val fileName = buildFileName()
        val csv = buildCsv(records)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/TaskPulse")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create the file in Downloads")
            try {
                resolver.openOutputStream(uri)?.use { write(it, csv) }
                    ?: throw IllegalStateException("Could not open the file for writing")
                resolver.update(
                    uri,
                    ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                    null,
                    null
                )
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            "Download/TaskPulse/$fileName"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "TaskPulse")
            dir.mkdirs()
            val file = File(dir, fileName)
            file.outputStream().use { write(it, csv) }
            file.absolutePath
        }
    }

    private fun buildFileName(): String {
        val model = Build.MODEL.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "TaskPulse_${model}_$stamp.csv"
    }

    private fun buildCsv(records: List<TaskRecord>): String {
        val sb = StringBuilder()
        sb.append(HEADER.joinToString(",")).append("\n")
        for (r in records) {
            val d = r.deviceState
            val row = listOf(
                r.id, r.experimentId, r.eventType, r.schedulerType, r.condition, r.repetition,
                r.createdAt, r.t0Elapsed, r.intervalMillis, r.durationMillis, r.targetIndex,
                r.scheduledTime, r.actualExecutionTime, r.executionDelayMillis, r.scheduledAt,
                r.actualAt, r.status, d.model, d.sdkInt, d.batteryPercentage,
                d.plugType, d.screenState, d.idleMode, d.lightIdleMode,
                d.standbyBucket, d.ignoringBatteryOptimizations, d.powerSaveMode,
                d.bootCount
            )
            sb.append(row.joinToString(",") { cell(it) }).append("\n")
        }
        return sb.toString()
    }

    /** One CSV cell: null -> empty, Boolean -> 1/0, text quoted when it contains , " or a newline. */
    private fun cell(value: Any?): String = when (value) {
        null -> ""
        is Boolean -> if (value) "1" else "0"
        else -> {
            val s = value.toString()
            if (s.contains(',') || s.contains('"') || s.contains('\n')) {
                "\"" + s.replace("\"", "\"\"") + "\""
            } else s
        }
    }

    private fun write(out: OutputStream, csv: String) {
        out.write(csv.toByteArray(Charsets.UTF_8))
    }
}