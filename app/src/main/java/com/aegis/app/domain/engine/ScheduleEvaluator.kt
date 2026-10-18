package com.aegis.app.domain.engine

import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CommitmentState
import com.aegis.app.domain.model.TimeWindow
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Single, testable schedule evaluator.
 *
 * Determines whether an app is allowed at a given time based on the committed schedule.
 * All schedule evaluation passes through this class to ensure a single source of truth.
 */
class ScheduleEvaluator {

    /**
     * Determines if an app is currently allowed to be used.
     *
     * @param packageName The package name of the app to check.
     * @param currentDateTime The current local date/time.
     * @param committedSchedules The list of committed app schedules.
     * @return An [AccessResult] describing whether the app is allowed or blocked.
     */
    fun isAppAllowed(
        packageName: String,
        currentDateTime: LocalDateTime,
        committedSchedules: List<AppSchedule>
    ): AccessResult {
        val schedule = committedSchedules.find { it.packageName == packageName }
            ?: return AccessResult.NotRestricted

        if (schedule.allowedWindows.isEmpty()) {
            return AccessResult.Blocked(
                appName = schedule.appName,
                reason = "No allowed time windows configured",
                nextAllowedTime = null
            )
        }

        val currentDay = currentDateTime.dayOfWeek
        val currentTime = currentDateTime.toLocalTime()

        // Check if current time falls within any allowed window
        for (window in schedule.allowedWindows) {
            if (isTimeInWindow(currentTime, currentDay, window)) {
                return AccessResult.Allowed(
                    appName = schedule.appName,
                    currentWindow = window,
                    windowEndsAt = window.endTime
                )
            }
        }

        // App is blocked - find the next allowed time
        val nextAllowed = findNextAllowedTime(currentDateTime, schedule.allowedWindows)
        return AccessResult.Blocked(
            appName = schedule.appName,
            reason = "Outside allowed time window",
            nextAllowedTime = nextAllowed
        )
    }

    /**
     * Checks if a given time and day fall within a time window.
     */
    fun isTimeInWindow(
        currentTime: LocalTime,
        currentDay: DayOfWeek,
        window: TimeWindow
    ): Boolean {
        if (window.isOvernight) {
            // Overnight window: e.g., 22:00-01:00
            // The window applies on the start day from startTime to midnight,
            // and on the next day from midnight to endTime.
            val isInStartPortion = currentDay in window.daysOfWeek &&
                    currentTime >= window.startTime
            
            // For the morning portion, we need to check if the PREVIOUS day was in daysOfWeek
            val previousDay = currentDay.minus(1)
            val isInEndPortion = previousDay in window.daysOfWeek &&
                    currentTime < window.endTime

            return isInStartPortion || isInEndPortion
        } else {
            // Normal window: e.g., 09:00-17:00
            return currentDay in window.daysOfWeek &&
                    currentTime >= window.startTime &&
                    currentTime < window.endTime
        }
    }

    /**
     * Finds the next time an app becomes allowed.
     *
     * @return The next allowed [LocalDateTime], or null if no future window exists.
     */
    fun findNextAllowedTime(
        currentDateTime: LocalDateTime,
        windows: List<TimeWindow>
    ): LocalDateTime? {
        if (windows.isEmpty()) return null

        val currentTime = currentDateTime.toLocalTime()
        val currentDay = currentDateTime.dayOfWeek

        // Search up to 8 days ahead (to handle weekly wrapping)
        for (dayOffset in 0L..7L) {
            val checkDate = currentDateTime.toLocalDate().plusDays(dayOffset)
            val checkDay = checkDate.dayOfWeek

            for (window in windows) {
                if (checkDay in window.daysOfWeek) {
                    val windowStart = checkDate.atTime(window.startTime)
                    if (windowStart.isAfter(currentDateTime)) {
                        return windowStart
                    }
                }
            }
        }
        return null
    }

    /**
     * Checks if the commitment has expired and should be unlocked.
     */
    fun isCommitmentExpired(
        commitment: CommitmentState,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): Boolean {
        return commitment.hasExpired(currentTimeMillis, currentElapsedRealtime)
    }

    /**
     * Gets the access status for all committed apps.
     */
    fun getAllAppStatuses(
        currentDateTime: LocalDateTime,
        committedSchedules: List<AppSchedule>
    ): Map<String, AccessResult> {
        return committedSchedules.associate { schedule ->
            schedule.packageName to isAppAllowed(
                schedule.packageName,
                currentDateTime,
                committedSchedules
            )
        }
    }
}

/**
 * Result of checking whether an app is currently allowed.
 */
sealed class AccessResult {
    /** App is not restricted by any schedule. */
    data object NotRestricted : AccessResult()

    /** App is currently within an allowed time window. */
    data class Allowed(
        val appName: String,
        val currentWindow: TimeWindow,
        val windowEndsAt: LocalTime
    ) : AccessResult()

    /** App is currently blocked. */
    data class Blocked(
        val appName: String,
        val reason: String,
        val nextAllowedTime: LocalDateTime?
    ) : AccessResult()
}
