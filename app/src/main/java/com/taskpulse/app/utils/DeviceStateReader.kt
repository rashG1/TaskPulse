package com.taskpulse.app.utils
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings

data class DeviceStateSnapshot(
    val elapsedRealtime: Long,
    val wallClockTime: Long,
    val batteryPercentage: Int?,
    val chargingStatus: String?,
    val plugType: String?,
    val screenState: String,
    val idleMode: Boolean,
    val lightIdleMode: Boolean?,
    val standbyBucket: String?,
    val ignoringBatteryOptimizations: Boolean,
    val powerSaveMode: Boolean,
    val bootCount: Int?
)

class DeviceStateReader(context: Context) {

    private val appContext = context.applicationContext

    fun read(): DeviceStateSnapshot {
        val powerManager =
            appContext.getSystemService(Context.POWER_SERVICE) as PowerManager

        val batteryIntent = appContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1

        val batteryPercentage =
            if (level >= 0 && scale > 0) (level * 100) / scale else null

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1

        val chargingStatus = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "CHARGING"
            BatteryManager.BATTERY_STATUS_FULL -> "FULL"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "DISCHARGING"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "NOT_CHARGING"
            else -> "UNKNOWN"
        }

        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        val plugType = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "WIRELESS"
            else -> "UNPLUGGED"
        }

        val standbyBucket = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val usageStatsManager = appContext.getSystemService(
                Context.USAGE_STATS_SERVICE
            ) as UsageStatsManager

            when (usageStatsManager.appStandbyBucket) {
                UsageStatsManager.STANDBY_BUCKET_ACTIVE -> "ACTIVE"
                UsageStatsManager.STANDBY_BUCKET_WORKING_SET -> "WORKING_SET"
                UsageStatsManager.STANDBY_BUCKET_FREQUENT -> "FREQUENT"
                UsageStatsManager.STANDBY_BUCKET_RARE -> "RARE"
                else -> "RESTRICTED_OR_UNKNOWN"
            }
        } else {
            null
        }

        val bootCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Settings.Global.getInt(
                appContext.contentResolver,
                Settings.Global.BOOT_COUNT,
                -1
            ).takeIf { it >= 0 }
        } else {
            null
        }

        return DeviceStateSnapshot(
            elapsedRealtime = SystemClock.elapsedRealtime(),
            wallClockTime = System.currentTimeMillis(),
            batteryPercentage = batteryPercentage,
            chargingStatus = chargingStatus,
            plugType = plugType,
            screenState = if (powerManager.isInteractive) "ON" else "OFF",
            idleMode = powerManager.isDeviceIdleMode,
            lightIdleMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                powerManager.isDeviceLightIdleMode
            } else {
                null
            },
            standbyBucket = standbyBucket,
            ignoringBatteryOptimizations = powerManager.isIgnoringBatteryOptimizations(
                appContext.packageName
            ),
            powerSaveMode = powerManager.isPowerSaveMode,
            bootCount = bootCount
        )
    }
}
