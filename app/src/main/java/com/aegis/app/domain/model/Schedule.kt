package com.aegis.app.domain.model

import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Represents a single allowed time window during which an app may be used.
 *
 * @property startTime Start of the allowed window (inclusive).
 * @property endTime End of the allowed window (exclusive).
 * @property daysOfWeek Days of the week this window applies. Empty means all days.
 *
 * Overnight windows are supported: if [endTime] is before [startTime], the window
 * spans midnight (e.g., 22:00–01:00 means from 10 PM to 1 AM the next day).
 */
data class TimeWindow(
    val startTime: LocalTime,
    val endTime: LocalTime,
    val daysOfWeek: Set<DayOfWeek> = DayOfWeek.entries.toSet()
) {
    /**
     * Whether this window crosses midnight.
     */
    val isOvernight: Boolean get() = endTime <= startTime && endTime != startTime

    /**
     * Validates this time window.
     * @return List of validation error messages, empty if valid.
     */
    fun validate(): List<String> {
        val errors = mutableListOf<String>()
        if (daysOfWeek.isEmpty()) {
            errors.add("At least one day of the week must be selected")
        }
        if (startTime == endTime) {
            errors.add("Start and end times cannot be the same")
        }
        return errors
    }
}

/**
 * Represents the restriction schedule for a single app.
 *
 * @property packageName The Android package name of the restricted app.
 * @property appName Human-readable app name.
 * @property allowedWindows The time windows during which this app may be used.
 *                          An empty list means the app is blocked at all times.
 */
data class AppSchedule(
    val packageName: String,
    val appName: String,
    val allowedWindows: List<TimeWindow> = emptyList(),
    val activationTimeMillis: Long = 0L,
    val activationElapsedRealtime: Long = -1L,
    val expiryTimeMillis: Long = 0L,
    val lastValidatedElapsedRealtime: Long = -1L
) {
    /**
     * Calculates remaining commitment time for this specific app in milliseconds.
     */
    fun remainingTimeMillis(currentTimeMillis: Long = System.currentTimeMillis(), currentElapsedRealtime: Long = -1L): Long {
        if (expiryTimeMillis <= 0L) return 0L
        val wallClockRemaining = expiryTimeMillis - currentTimeMillis
        if (activationElapsedRealtime >= 0 && currentElapsedRealtime >= 0) {
            val totalDuration = expiryTimeMillis - activationTimeMillis
            val elapsedSinceActivation = currentElapsedRealtime - activationElapsedRealtime
            val elapsedRemaining = totalDuration - elapsedSinceActivation
            return maxOf(0L, minOf(wallClockRemaining, elapsedRemaining))
        }
        return maxOf(0L, wallClockRemaining)
    }

    /**
     * Checks if this app's commitment has expired.
     */
    fun hasExpired(currentTimeMillis: Long = System.currentTimeMillis(), currentElapsedRealtime: Long = -1L): Boolean {
        if (expiryTimeMillis <= 0L) return false
        return remainingTimeMillis(currentTimeMillis, currentElapsedRealtime) <= 0L
    }

    /**
     * Checks if this app is currently committed.
     */
    fun isCommitted(currentTimeMillis: Long = System.currentTimeMillis(), currentElapsedRealtime: Long = -1L): Boolean {
        if (expiryTimeMillis <= 0L) return true
        return !hasExpired(currentTimeMillis, currentElapsedRealtime)
    }
    /**
     * Validates all time windows and checks for overlapping windows.
     * @return List of validation error messages, empty if valid.
     */
    fun validate(): List<String> {
        val errors = mutableListOf<String>()
        allowedWindows.forEachIndexed { index, window ->
            window.validate().forEach { error ->
                errors.add("Window ${index + 1}: $error")
            }
        }
        // Check for overlapping windows on the same day
        for (day in DayOfWeek.entries) {
            val windowsForDay = allowedWindows.filter { day in it.daysOfWeek }
            for (i in windowsForDay.indices) {
                for (j in i + 1 until windowsForDay.size) {
                    if (windowsOverlap(windowsForDay[i], windowsForDay[j])) {
                        errors.add(
                            "Windows overlap on $day: " +
                            "${windowsForDay[i].startTime}-${windowsForDay[i].endTime} and " +
                            "${windowsForDay[j].startTime}-${windowsForDay[j].endTime}"
                        )
                    }
                }
            }
        }
        return errors
    }

    private fun windowsOverlap(a: TimeWindow, b: TimeWindow): Boolean {
        // Convert windows to minute ranges for overlap checking
        val aRanges = toMinuteRanges(a)
        val bRanges = toMinuteRanges(b)
        return aRanges.any { aRange ->
            bRanges.any { bRange ->
                aRange.first < bRange.second && bRange.first < aRange.second
            }
        }
    }

    private fun toMinuteRanges(w: TimeWindow): List<Pair<Int, Int>> {
        val startMin = w.startTime.hour * 60 + w.startTime.minute
        val endMin = w.endTime.hour * 60 + w.endTime.minute
        return if (w.isOvernight) {
            // Split into two ranges: start->midnight, midnight->end
            listOf(startMin to 24 * 60, 0 to endMin)
        } else {
            listOf(startMin to endMin)
        }
    }
}
