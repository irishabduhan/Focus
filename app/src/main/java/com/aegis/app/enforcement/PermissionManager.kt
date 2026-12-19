package com.aegis.app.enforcement

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Status of battery optimization exemption.
 */
enum class BatteryOptimizationStatus {
    GRANTED,
    NOT_GRANTED,
    UNABLE_TO_VERIFY
}

/**
 * Manages enforcement-related permissions and provides status checks.
 */
class PermissionManager(private val context: Context) {

    /**
     * Overall permission health status.
     */
    data class PermissionStatus(
        val usageStatsGranted: Boolean,
        val overlayGranted: Boolean,
        val batteryOptimizationExempt: Boolean,
        val notificationPermissionGranted: Boolean,
        val batteryOptimizationStatus: BatteryOptimizationStatus =
            if (batteryOptimizationExempt) BatteryOptimizationStatus.GRANTED else BatteryOptimizationStatus.NOT_GRANTED
    ) {
        val allCriticalGranted: Boolean
            get() = usageStatsGranted && overlayGranted

        val allGranted: Boolean
            get() = usageStatsGranted && overlayGranted &&
                    batteryOptimizationExempt && notificationPermissionGranted
    }

    /**
     * Checks all required permissions.
     */
    fun checkPermissions(): PermissionStatus {
        val batteryStatus = getBatteryOptimizationStatus()
        return PermissionStatus(
            usageStatsGranted = hasUsageStatsPermission(),
            overlayGranted = hasOverlayPermission(),
            batteryOptimizationExempt = (batteryStatus == BatteryOptimizationStatus.GRANTED),
            notificationPermissionGranted = hasNotificationPermission(),
            batteryOptimizationStatus = batteryStatus
        )
    }

    /**
     * Checks if usage stats permission is granted.
     * Required for foreground app detection.
     */
    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Checks if overlay (draw over other apps) permission is granted.
     * Required for the blocking screen.
     */
    fun hasOverlayPermission(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    /**
     * Checks the precise battery optimization status.
     * Returns GRANTED, NOT_GRANTED, or UNABLE_TO_VERIFY.
     */
    fun getBatteryOptimizationStatus(): BatteryOptimizationStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            // Android versions prior to Marshmallow (API 23) do not have Doze battery optimization.
            return BatteryOptimizationStatus.GRANTED
        }
        return try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (powerManager == null) {
                BatteryOptimizationStatus.UNABLE_TO_VERIFY
            } else if (powerManager.isIgnoringBatteryOptimizations(context.packageName)) {
                BatteryOptimizationStatus.GRANTED
            } else {
                BatteryOptimizationStatus.NOT_GRANTED
            }
        } catch (_: Exception) {
            BatteryOptimizationStatus.UNABLE_TO_VERIFY
        }
    }

    /**
     * Checks if the app is exempt from battery optimization.
     * Important for reliable background enforcement.
     */
    fun isBatteryOptimizationExempt(): Boolean {
        return getBatteryOptimizationStatus() == BatteryOptimizationStatus.GRANTED
    }

    /**
     * Checks if notification permission is granted (Android 13+).
     */
    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Creates an intent to open Usage Stats settings.
     */
    fun getUsageStatsSettingsIntent(): Intent {
        return Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    /**
     * Creates an intent to open Overlay settings for this app.
     */
    fun getOverlaySettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
    }

    /**
     * Creates a fallback intent to open Battery Optimization settings for this app.
     */
    fun getBatteryOptimizationIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
    }

    /**
     * Safely opens battery optimization settings using a prioritized chain of intents:
     * 1. ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (app-specific direct exemption dialog)
     * 2. ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS (system battery optimization screen)
     * 3. ACTION_APPLICATION_DETAILS_SETTINGS (app info screen with battery settings)
     * 4. ACTION_POWER_USAGE_SUMMARY (power usage settings)
     * 5. ACTION_BATTERY_SAVER_SETTINGS (battery saver screen)
     * 6. ACTION_SETTINGS (general device settings)
     *
     * Handles missing activities, custom ROM restrictions, and Android versions without crashing.
     * @return true if an activity was successfully started; false otherwise.
     */
    fun openBatteryOptimizationSettings(context: Context): Boolean {
        val packageName = context.packageName
        val intentsToTry = mutableListOf<Intent>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // 1. App-specific direct battery optimization request
            intentsToTry.add(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
            )
            // 2. System list of battery optimization exclusions
            intentsToTry.add(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            )
        }

        // 3. App Details screen where users can configure battery mode on Android 12+
        intentsToTry.add(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
        )

        // 4. Power usage summary
        intentsToTry.add(
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
        )

        // 5. Battery saver settings
        intentsToTry.add(
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        )

        // 6. Generic system settings
        intentsToTry.add(
            Intent(Settings.ACTION_SETTINGS)
        )

        for (intent in intentsToTry) {
            try {
                if (context !is Activity) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
                // Try next intent in priority order
            }
        }

        return false
    }

    /**
     * Creates an intent to open the app's notification settings.
     */
    fun getNotificationSettingsIntent(): Intent {
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    }
}
