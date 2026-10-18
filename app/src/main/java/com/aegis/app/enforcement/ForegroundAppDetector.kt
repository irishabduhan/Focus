package com.aegis.app.enforcement

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

/**
 * Detects the current foreground application using UsageStatsManager.
 *
 * Requires the PACKAGE_USAGE_STATS permission, which must be granted
 * by the user through Settings > Apps > Special access > Usage data access.
 */
class ForegroundAppDetector(private val context: Context) {

    /**
     * Gets the package name of the currently foreground application.
     * Uses UsageEvents for the most accurate, recent foreground detection.
     *
     * @return The package name of the foreground app, or null if detection fails.
     */
    fun getForegroundPackage(): String? {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE)
                as? UsageStatsManager ?: return null

        val endTime = System.currentTimeMillis()
        val startTime = endTime - 5000 // Check last 5 seconds

        val usageEvents = try {
            usageStatsManager.queryEvents(startTime, endTime)
        } catch (e: SecurityException) {
            // Permission not granted
            return null
        }

        var foregroundPackage: String? = null
        val event = UsageEvents.Event()

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                foregroundPackage = event.packageName
            }
        }

        return foregroundPackage
    }

    /**
     * Checks if usage stats permission is granted.
     */
    fun hasUsageStatsPermission(): Boolean {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE)
                as? UsageStatsManager ?: return false

        val endTime = System.currentTimeMillis()
        val startTime = endTime - 60_000

        return try {
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                startTime,
                endTime
            )
            stats != null && stats.isNotEmpty()
        } catch (e: SecurityException) {
            false
        }
    }
}
