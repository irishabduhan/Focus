package com.aegis.app.enforcement

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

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
        val notificationPermissionGranted: Boolean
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
        return PermissionStatus(
            usageStatsGranted = hasUsageStatsPermission(),
            overlayGranted = hasOverlayPermission(),
            batteryOptimizationExempt = isBatteryOptimizationExempt(),
            notificationPermissionGranted = hasNotificationPermission()
        )
    }

    /**
     * Checks if usage stats permission is granted.
     * Required for foreground app detection.
     */
    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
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
     * Checks if the app is exempt from battery optimization.
     * Important for reliable background enforcement.
     */
    fun isBatteryOptimizationExempt(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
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
     * Creates an intent to open Battery Optimization settings for this app.
     */
    fun getBatteryOptimizationIntent(): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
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
