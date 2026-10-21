package com.aegis.app.domain.model

import android.os.SystemClock

/**
 * Represents the four states of the Block–Then–Allow Access Cycle.
 *
 * State machine:
 *   LOCKED_IDLE ──(launch attempt)──> BLOCKED_WAIT
 *   BLOCKED_WAIT ──(block duration expires)──> TEMPORARILY_ALLOWED
 *   TEMPORARILY_ALLOWED ──(allowed duration expires)──> RELOCKED
 *   RELOCKED ──(user exits app / app not foreground)──> LOCKED_IDLE
 *   DISABLED ──(feature off)
 */
enum class CycleAccessState {
    /** Block–Then–Allow cycle is disabled for this app. */
    DISABLED,

    /** The app is locked. The next genuine launch attempt starts a BLOCKED_WAIT phase. */
    LOCKED_IDLE,

    /** A blocked phase is active. The app must not be usable during this phase. Countdown to allowed. */
    BLOCKED_WAIT,

    /** The allowed phase is active. The user may use the app during this phase. */
    TEMPORARILY_ALLOWED,

    /** The allowed phase has expired. The app is relocked and must be blocked again. */
    RELOCKED
}

/**
 * Restriction policy to restore when access cycle is disabled.
 */
enum class CycleRestorePolicy {
    /** Restore the user's committed or draft schedule. */
    RESTORE_SCHEDULE,

    /** Block the app completely outside allowed access windows. */
    BLOCK_COMPLETELY
}

/**
 * State and configuration for an app's Block–Then–Allow Access Cycle.
 *
 * The cycle works as follows:
 * - User selects duration D (in minutes, 1–60).
 * - Launch attempt starts Phase A (BLOCKED_WAIT) for D minutes.
 * - After Phase A, transitions to Phase B (TEMPORARILY_ALLOWED) for D minutes.
 * - After Phase B, transitions to RELOCKED, then back to LOCKED_IDLE.
 * - Total cycle = 2 × D minutes.
 *
 * @property packageName The Android package name of the app.
 * @property isEnabled Whether the Block–Then–Allow cycle is enabled for this app.
 * @property currentState The current cycle state.
 * @property cycleDurationMinutes The duration D in minutes (1–60). Each phase lasts D minutes.
 * @property cycleStartMillis Wall-clock time when the current cycle started (launch attempt).
 * @property cycleStartElapsedRealtime Monotonic clock when the cycle started.
 * @property blockedDeadlineMillis Wall-clock time when BLOCKED_WAIT ends and TEMPORARILY_ALLOWED begins.
 * @property allowedDeadlineMillis Wall-clock time when TEMPORARILY_ALLOWED ends.
 * @property blockedStartElapsedRealtime Monotonic clock when blocked phase started.
 * @property allowedStartElapsedRealtime Monotonic clock when allowed phase started (-1 if not yet started).
 * @property lastLaunchAttemptMillis Wall-clock time of the last launch attempt.
 * @property restorePolicy The policy or schedule to restore upon disabling.
 */
data class AppAccessCycle(
    val packageName: String,
    val isEnabled: Boolean = false,
    val currentState: CycleAccessState = CycleAccessState.DISABLED,
    val cycleDurationMinutes: Int = DEFAULT_DURATION_MINUTES,
    val cycleStartMillis: Long = 0L,
    val cycleStartElapsedRealtime: Long = -1L,
    val blockedDeadlineMillis: Long = 0L,
    val allowedDeadlineMillis: Long = 0L,
    val blockedStartElapsedRealtime: Long = -1L,
    val allowedStartElapsedRealtime: Long = -1L,
    val lastLaunchAttemptMillis: Long = 0L,
    val restorePolicy: CycleRestorePolicy = CycleRestorePolicy.RESTORE_SCHEDULE,

    // Legacy fields for DB migration compatibility (kept but unused by new logic)
    @Deprecated("Use cycleDurationMinutes instead")
    val durationSeconds: Long = DEFAULT_DURATION_MINUTES * 60L,
    @Deprecated("Use cycleStartMillis instead")
    val windowStartMillis: Long = 0L,
    @Deprecated("Use cycleStartElapsedRealtime instead")
    val windowStartElapsedRealtime: Long = -1L,
    @Deprecated("Use allowedDeadlineMillis instead")
    val windowExpiryMillis: Long = 0L,
    @Deprecated("Use lastLaunchAttemptMillis instead")
    val lastAccessGrantMillis: Long = 0L
) {
    companion object {
        /** Default duration: 5 minutes per phase. */
        const val DEFAULT_DURATION_MINUTES = 5

        /** Minimum allowed duration in minutes. */
        const val MIN_DURATION_MINUTES = 1

        /** Maximum allowed duration in minutes. */
        const val MAX_DURATION_MINUTES = 60

        /** Creates a disabled cycle state for an app. */
        fun createDefault(packageName: String): AppAccessCycle {
            return AppAccessCycle(
                packageName = packageName,
                isEnabled = false,
                currentState = CycleAccessState.DISABLED
            )
        }

        /** Creates an enabled cycle state initialized in LOCKED_IDLE state. */
        fun createEnabled(
            packageName: String,
            durationMinutes: Int = DEFAULT_DURATION_MINUTES
        ): AppAccessCycle {
            val validDuration = durationMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
            return AppAccessCycle(
                packageName = packageName,
                isEnabled = true,
                currentState = CycleAccessState.LOCKED_IDLE,
                cycleDurationMinutes = validDuration,
                durationSeconds = validDuration * 60L
            )
        }

        /** Validates duration is within range. */
        fun isValidDuration(minutes: Int): Boolean {
            return minutes in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES
        }
    }

    /** Duration of each phase in milliseconds. */
    val phaseDurationMs: Long
        get() = cycleDurationMinutes * 60L * 1000L

    /**
     * Checks if the BLOCKED_WAIT phase is currently active (not expired).
     * Uses both wall-clock and monotonic time checks for tamper resistance.
     */
    fun isBlockedPhaseActive(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Boolean {
        if (!isEnabled) return false
        if (currentState != CycleAccessState.BLOCKED_WAIT) return false
        if (cycleStartMillis <= 0L || blockedDeadlineMillis <= 0L) return false

        // Wall-clock check
        if (currentTimeMillis >= blockedDeadlineMillis) return false

        // Guard against wall-clock moving backward before start time
        if (currentTimeMillis < cycleStartMillis) return false

        // Monotonic check if started within the current boot cycle
        if (blockedStartElapsedRealtime > 0 && currentElapsedRealtime >= blockedStartElapsedRealtime) {
            val elapsedMs = currentElapsedRealtime - blockedStartElapsedRealtime
            if (elapsedMs >= phaseDurationMs) {
                return false
            }
        }

        return true
    }

    /**
     * Checks if the TEMPORARILY_ALLOWED phase is currently active (not expired).
     */
    fun isAllowedPhaseActive(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Boolean {
        if (!isEnabled) return false
        if (currentState != CycleAccessState.TEMPORARILY_ALLOWED) return false
        if (blockedDeadlineMillis <= 0L || allowedDeadlineMillis <= 0L) return false

        // Wall-clock check: must be past blocked deadline and before allowed deadline
        if (currentTimeMillis >= allowedDeadlineMillis) return false
        if (currentTimeMillis < blockedDeadlineMillis) return false

        // Monotonic check if allowed phase started within the current boot cycle
        if (allowedStartElapsedRealtime > 0 && currentElapsedRealtime >= allowedStartElapsedRealtime) {
            val elapsedMs = currentElapsedRealtime - allowedStartElapsedRealtime
            if (elapsedMs >= phaseDurationMs) {
                return false
            }
        }

        return true
    }

    /**
     * Calculates remaining seconds of the BLOCKED_WAIT phase.
     */
    fun blockedRemainingSeconds(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Long {
        if (!isBlockedPhaseActive(currentTimeMillis, currentElapsedRealtime)) return 0L

        val wallClockRemaining = (blockedDeadlineMillis - currentTimeMillis) / 1000L

        if (blockedStartElapsedRealtime > 0 && currentElapsedRealtime >= blockedStartElapsedRealtime) {
            val monotonicRemaining = (phaseDurationMs - (currentElapsedRealtime - blockedStartElapsedRealtime)) / 1000L
            return minOf(wallClockRemaining, monotonicRemaining).coerceAtLeast(0L)
        }

        return wallClockRemaining.coerceAtLeast(0L)
    }

    /**
     * Calculates remaining seconds of the TEMPORARILY_ALLOWED phase.
     */
    fun allowedRemainingSeconds(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Long {
        if (!isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) return 0L

        val wallClockRemaining = (allowedDeadlineMillis - currentTimeMillis) / 1000L

        if (allowedStartElapsedRealtime > 0 && currentElapsedRealtime >= allowedStartElapsedRealtime) {
            val monotonicRemaining = (phaseDurationMs - (currentElapsedRealtime - allowedStartElapsedRealtime)) / 1000L
            return minOf(wallClockRemaining, monotonicRemaining).coerceAtLeast(0L)
        }

        return wallClockRemaining.coerceAtLeast(0L)
    }

    /**
     * Evaluates and returns the appropriate [CycleAccessState] for the given time,
     * detecting deadline expiration without modifying the object.
     */
    fun evaluateCurrentState(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): CycleAccessState {
        if (!isEnabled) return CycleAccessState.DISABLED

        return when (currentState) {
            CycleAccessState.DISABLED -> CycleAccessState.DISABLED
            CycleAccessState.LOCKED_IDLE -> CycleAccessState.LOCKED_IDLE
            CycleAccessState.BLOCKED_WAIT -> {
                if (isBlockedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    CycleAccessState.BLOCKED_WAIT
                } else {
                    // Blocked phase expired → should transition to allowed
                    CycleAccessState.TEMPORARILY_ALLOWED
                }
            }
            CycleAccessState.TEMPORARILY_ALLOWED -> {
                if (isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    CycleAccessState.TEMPORARILY_ALLOWED
                } else {
                    CycleAccessState.RELOCKED
                }
            }
            CycleAccessState.RELOCKED -> CycleAccessState.RELOCKED
        }
    }

    // === Legacy compatibility ===
    // These delegate to the new fields for backward compatibility with old code paths

    /**
     * Legacy: checks if access is allowed (maps to isAllowedPhaseActive).
     */
    @Deprecated("Use isAllowedPhaseActive instead")
    fun isWindowActive(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Boolean = isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)

    /**
     * Legacy: remaining seconds of allowed phase.
     */
    @Deprecated("Use allowedRemainingSeconds instead")
    fun remainingSeconds(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Long = allowedRemainingSeconds(currentTimeMillis, currentElapsedRealtime)
}
