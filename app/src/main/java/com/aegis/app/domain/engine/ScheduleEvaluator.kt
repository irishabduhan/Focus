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
     * Precedence:
     * 1. Valid, explicitly scoped temporary authorization (30-minute unlock).
     * 2. Existing committed seven-day schedule.
     * 3. Default blocked outside allowed windows.
     *
     * @param packageName The package name of the app to check.
     * @param currentDateTime The current local date/time.
     * @param committedSchedules The list of committed app schedules.
     * @param temporaryAuthorization Optional active 30-minute unlock authorization.
     * @param currentTimeMillis Wall-clock time for authorization verification.
     * @param currentElapsedRealtime Monotonic clock for tamper-resistant expiry.
     * @return An [AccessResult] describing whether the app is allowed or blocked.
     */
    fun isAppAllowed(
        packageName: String,
        currentDateTime: LocalDateTime,
        committedSchedules: List<AppSchedule>,
        temporaryAuthorization: com.aegis.app.domain.model.TemporaryAuthorization? = null,
        accessCycle: com.aegis.app.domain.model.AppAccessCycle? = null,
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = android.os.SystemClock.elapsedRealtime()
    ): AccessResult {
        val schedule = committedSchedules.find { it.packageName == packageName }
        val appName = schedule?.appName ?: packageName

        // Check if schedule commitment is active (or legacy/test schedule without explicit timestamps)
        val isScheduleActive = schedule != null && schedule.isCommitted(currentTimeMillis, currentElapsedRealtime)

        // If neither restricted by active schedule commitment nor configured with an enabled access cycle, it's not restricted
        if (!isScheduleActive && (accessCycle == null || !accessCycle.isEnabled)) {
            return AccessResult.NotRestricted
        }

        // Precedence Rule 1: Check temporary unlock authorization (30-minute dual-approver grant)
        if (temporaryAuthorization != null &&
            temporaryAuthorization.isAppAuthorized(packageName, currentTimeMillis, currentElapsedRealtime)
        ) {
            val remainingSec = temporaryAuthorization.remainingSeconds(currentTimeMillis, currentElapsedRealtime)
            return AccessResult.TemporarilyUnlocked(
                appName = appName,
                remainingSeconds = remainingSec,
                authorizationExpiresAtMillis = temporaryAuthorization.expiresAtMillis
            )
        }

        // Precedence Rule 2: Check if current time falls within any allowed schedule window
        val currentDay = currentDateTime.dayOfWeek
        val currentTime = currentDateTime.toLocalTime()

        if (schedule != null && schedule.allowedWindows.isNotEmpty()) {
            for (window in schedule.allowedWindows) {
                if (isTimeInWindow(currentTime, currentDay, window)) {
                    return AccessResult.Allowed(
                        appName = appName,
                        currentWindow = window,
                        windowEndsAt = window.endTime
                    )
                }
            }
        }

        // Precedence Rule 3: Check On-Demand Access Cycle with Mandatory Cooldown (when outside scheduled allowed windows)
        if (accessCycle != null && accessCycle.isEnabled) {
            if (accessCycle.isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                val remainingSec = accessCycle.allowedRemainingSeconds(currentTimeMillis, currentElapsedRealtime)
                return AccessResult.CycleAccessAllowed(
                    appName = appName,
                    remainingSeconds = remainingSec,
                    expiresAtMillis = accessCycle.allowedDeadlineMillis
                )
            } else {
                val state = accessCycle.normalizedState()
                val isModeA = accessCycle.restrictionMode == com.aegis.app.domain.model.RestrictionMode.MODE_A_BLOCK_FIRST

                val reason = when {
                    isModeA && state == com.aegis.app.domain.model.CycleAccessState.BLOCKED_WAIT -> {
                        val remSec = accessCycle.cooldownRemainingSeconds(currentTimeMillis, currentElapsedRealtime)
                        val min = remSec / 60
                        val sec = remSec % 60
                        String.format("Wait period active: Access available in %02d:%02d", min, sec)
                    }
                    isModeA && state == com.aegis.app.domain.model.CycleAccessState.READY_TO_USE -> {
                        "Mode A — Block First: Wait ${accessCycle.modeABlockMinutes}m before access is granted."
                    }
                    !isModeA && state == com.aegis.app.domain.model.CycleAccessState.COOLDOWN -> {
                        val remSec = accessCycle.cooldownRemainingSeconds(currentTimeMillis, currentElapsedRealtime)
                        val min = remSec / 60
                        val sec = remSec % 60
                        String.format("Cooldown Active: Access available in %02d:%02d", min, sec)
                    }
                    !isModeA && state == com.aegis.app.domain.model.CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT -> {
                        "Cooldown complete. Launch app to begin access window."
                    }
                    !isModeA && state == com.aegis.app.domain.model.CycleAccessState.READY_TO_USE -> {
                        "Ready to use. Launch app to begin access window."
                    }
                    state == com.aegis.app.domain.model.CycleAccessState.IN_USE_WINDOW -> {
                        if (isModeA) "Access window expired. App is restricted."
                        else "Allowed access expired. App is in cooldown."
                    }
                    else -> "Restricted by on-demand access policy."
                }

                val hasActiveTimer = (isModeA && state == com.aegis.app.domain.model.CycleAccessState.BLOCKED_WAIT) ||
                        (!isModeA && state == com.aegis.app.domain.model.CycleAccessState.COOLDOWN)

                val nextAllowedDateTime = if (hasActiveTimer && accessCycle.cooldownDeadlineMillis > currentTimeMillis) {
                    val remainingMs = accessCycle.cooldownDeadlineMillis - currentTimeMillis
                    currentDateTime.plus(remainingMs, ChronoUnit.MILLIS)
                } else null

                return AccessResult.Blocked(
                    appName = appName,
                    reason = reason,
                    nextAllowedTime = nextAllowedDateTime
                )
            }
        }

        if (schedule == null || schedule.allowedWindows.isEmpty()) {
            return AccessResult.Blocked(
                appName = appName,
                reason = "No allowed time windows configured",
                nextAllowedTime = null
            )
        }

        // App is blocked by schedule outside allowed windows - find next allowed time
        val nextAllowed = findNextAllowedTime(currentDateTime, schedule.allowedWindows)
        return AccessResult.Blocked(
            appName = appName,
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
        committedSchedules: List<AppSchedule>,
        temporaryAuthorization: com.aegis.app.domain.model.TemporaryAuthorization? = null,
        accessCycles: Map<String, com.aegis.app.domain.model.AppAccessCycle> = emptyMap(),
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = android.os.SystemClock.elapsedRealtime()
    ): Map<String, AccessResult> {
        return committedSchedules.associate { schedule ->
            schedule.packageName to isAppAllowed(
                packageName = schedule.packageName,
                currentDateTime = currentDateTime,
                committedSchedules = committedSchedules,
                temporaryAuthorization = temporaryAuthorization,
                accessCycle = accessCycles[schedule.packageName],
                currentTimeMillis = currentTimeMillis,
                currentElapsedRealtime = currentElapsedRealtime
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

    /** App is unlocked temporarily via approved dual-approver grant. */
    data class TemporarilyUnlocked(
        val appName: String,
        val remainingSeconds: Long,
        val authorizationExpiresAtMillis: Long
    ) : AccessResult()

    /** App is unlocked via an active 5-Minute Access Cycle window. */
    data class CycleAccessAllowed(
        val appName: String,
        val remainingSeconds: Long,
        val expiresAtMillis: Long
    ) : AccessResult()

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
