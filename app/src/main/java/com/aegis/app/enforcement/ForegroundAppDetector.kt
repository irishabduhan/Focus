package com.aegis.app.enforcement

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.util.Log

/**
 * Detects the current foreground application using UsageStatsManager.
 *
 * Requires the PACKAGE_USAGE_STATS permission, which must be granted
 * by the user through Settings > Apps > Special access > Usage data access.
 */
class ForegroundAppDetector(private val context: Context) {

    companion object {
        private const val TAG = "ForegroundAppDetector"
        private const val EVENTS_QUERY_WINDOW_MS = 30_000L // 30 seconds
        private const val STATS_QUERY_WINDOW_MS = 300_000L // 5 minutes
    }

    /**
     * Gets the package name of the currently foreground application.
     * Uses UsageEvents with an extended window, tracking activity state changes,
     * with fallback to queryUsageStats sorted by lastTimeUsed.
     *
     * @return The package name of the foreground app, or null if detection fails.
     */
    fun getForegroundPackage(): String? {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE)
                as? UsageStatsManager ?: return null

        val endTime = System.currentTimeMillis()
        val startTime = endTime - EVENTS_QUERY_WINDOW_MS

        val usageEvents = try {
            usageStatsManager.queryEvents(startTime, endTime)
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException querying usage events", e)
            return null
        }

        var lastResumedPkg: String? = null
        var lastResumedTime = 0L
        var lastPausedPkg: String? = null
        var lastPausedTime = 0L

        val event = UsageEvents.Event()

        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (event.timeStamp >= lastResumedTime) {
                        lastResumedPkg = event.packageName
                        lastResumedTime = event.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    if (event.timeStamp >= lastPausedTime) {
                        lastPausedPkg = event.packageName
                        lastPausedTime = event.timeStamp
                    }
                }
            }
        }

        if (lastResumedPkg != null) {
            if (lastPausedPkg != lastResumedPkg || lastResumedTime >= lastPausedTime) {
                Log.d(TAG, "Detected foreground package via UsageEvents: $lastResumedPkg")
                return lastResumedPkg
            }
        }

        // Fallback: Query UsageStats over the last 5 minutes and find package with max lastTimeUsed
        try {
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                endTime - STATS_QUERY_WINDOW_MS,
                endTime
            )
            if (!stats.isNullOrEmpty()) {
                val mostRecent = stats
                    .filter { it.lastTimeUsed > 0 }
                    .maxByOrNull { it.lastTimeUsed }
                if (mostRecent != null) {
                    Log.d(TAG, "Fallback detected foreground package via queryUsageStats: ${mostRecent.packageName}")
                    return mostRecent.packageName
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException querying usage stats", e)
        }

        return null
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
