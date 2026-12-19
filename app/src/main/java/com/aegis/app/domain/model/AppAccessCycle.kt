package com.aegis.app.domain.model

import android.os.SystemClock

/**
 * Restriction modes supported by Aegis On-Demand App Access:
 *
 * 1. [MODE_A_BLOCK_FIRST]:
 *    When user attempts to open a restricted app:
 *    - Block access for X minutes.
 *    - After X minutes, allow access for Y minutes (automatically transitions).
 *    - When Y expires, block the app again.
 *
 * 2. [MODE_B_USE_FIRST]:
 *    When user attempts to open a restricted app:
 *    - Allow access immediately for X minutes.
 *    - When X expires, block the app for Y minutes (cooldown).
 *    - After Y expires, keep the app blocked until the user attempts to open it again.
 *    - On that next attempt, grant access for X minutes and repeat the cycle.
 */
enum class RestrictionMode {
    /**
     * Mode A — Block First: Wait before using the app; access is granted after the initial block.
     * Automatically transitions to its allowed phase when X expires.
     */
    MODE_A_BLOCK_FIRST,

    /**
     * Mode B — Use First: Use the app immediately; access is blocked afterward until the cooldown ends and you try again.
     * Requires a new user launch attempt after cooldown ends.
     */
    MODE_B_USE_FIRST;

    val displayName: String
        get() = when (this) {
            MODE_A_BLOCK_FIRST -> "Mode A — Block First"
            MODE_B_USE_FIRST -> "Mode B — Use First"
        }

    val shortDescription: String
        get() = when (this) {
            MODE_A_BLOCK_FIRST -> "Wait before using the app; access is granted after the initial block."
            MODE_B_USE_FIRST -> "Use the app immediately; access is blocked afterward until the cooldown ends and you try again."
        }

    val transitionBehaviorExplanation: String
        get() = when (this) {
            MODE_A_BLOCK_FIRST -> "Mode A automatically transitions to its allowed phase when the wait period ends."
            MODE_B_USE_FIRST -> "Mode B requires a new user attempt after the cooldown ends; it does not automatically unlock."
        }

    companion object {
        val DEFAULT = MODE_B_USE_FIRST
    }
}

/**
 * Represents the states of the On-Demand Access cycle for both Mode A and Mode B.
 */
enum class CycleAccessState {
    /** Feature is disabled for this app. */
    DISABLED,

    /** App is eligible/waiting for user's launch attempt. Timers not started. */
    READY_TO_USE,

    /** Mode A: User attempted launch; app is actively blocked for mandatory X-duration wait. */
    BLOCKED_WAIT,

    /** App is actively in permitted use window (Y minutes in Mode A; X minutes in Mode B). */
    IN_USE_WINDOW,

    /** Mode B: Allowed window expired; app is actively blocked for mandatory Y-duration cooldown. */
    COOLDOWN,

    /** Mode B: Mandatory Y cooldown elapsed; app remains inaccessible until user makes a new launch attempt. */
    COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT,

    // Legacy aliases for backward compatibility
    @Deprecated("Use READY_TO_USE instead", ReplaceWith("READY_TO_USE"))
    LOCKED_IDLE,

    @Deprecated("Use IN_USE_WINDOW instead", ReplaceWith("IN_USE_WINDOW"))
    TEMPORARILY_ALLOWED,

    @Deprecated("Use COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT instead", ReplaceWith("COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT"))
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
 * State and configuration for an app's On-Demand Access cycle.
 * Supports both [RestrictionMode.MODE_A_BLOCK_FIRST] and [RestrictionMode.MODE_B_USE_FIRST].
 *
 * Each restricted app has its own:
 * - Selected restriction mode
 * - Mode A durations: X (Wait/Block) and Y (Access/Allow)
 * - Mode B durations: X (Usage/Allow) and Y (Cooldown/Block)
 * - Current cycle state and deadlines
 *
 * @property packageName The Android package name of the app.
 * @property isEnabled Whether on-demand access is enabled for this app.
 * @property restrictionMode Which restriction mode is active for this app.
 * @property currentState The current cycle state.
 * @property allowedDurationMinutes Active allowed duration in minutes (Y in Mode A; X in Mode B).
 * @property blockedDurationMinutes Active blocked duration in minutes (X in Mode A; Y in Mode B).
 * @property modeABlockMinutes Mode A initial block duration X in minutes.
 * @property modeAAllowMinutes Mode A allowed duration Y in minutes.
 * @property modeBAllowMinutes Mode B initial allowed duration X in minutes.
 * @property modeBBlockMinutes Mode B cooldown duration Y in minutes.
 * @property allowedStartMillis Wall-clock time when current IN_USE_WINDOW started.
 * @property allowedDeadlineMillis Wall-clock time when current IN_USE_WINDOW ends.
 * @property allowedStartElapsedRealtime Monotonic clock when IN_USE_WINDOW started.
 * @property cooldownStartMillis Wall-clock time when current COOLDOWN or BLOCKED_WAIT started.
 * @property cooldownDeadlineMillis Wall-clock time when current COOLDOWN or BLOCKED_WAIT ends.
 * @property cooldownStartElapsedRealtime Monotonic clock when COOLDOWN or BLOCKED_WAIT started.
 * @property lastLaunchAttemptMillis Wall-clock time of the last launch attempt.
 * @property lastAccessGrantMillis Wall-clock time of the last successful access grant.
 * @property restorePolicy The policy or schedule to restore upon disabling.
 */
data class AppAccessCycle(
    val packageName: String,
    val isEnabled: Boolean = false,
    val restrictionMode: RestrictionMode = RestrictionMode.MODE_B_USE_FIRST,
    val currentState: CycleAccessState = CycleAccessState.DISABLED,
    val allowedDurationMinutes: Int = DEFAULT_ALLOWED_DURATION_MINUTES,
    val blockedDurationMinutes: Int = DEFAULT_BLOCKED_DURATION_MINUTES,
    val modeABlockMinutes: Int = DEFAULT_BLOCKED_DURATION_MINUTES,
    val modeAAllowMinutes: Int = DEFAULT_ALLOWED_DURATION_MINUTES,
    val modeBAllowMinutes: Int = DEFAULT_ALLOWED_DURATION_MINUTES,
    val modeBBlockMinutes: Int = DEFAULT_BLOCKED_DURATION_MINUTES,
    val allowedStartMillis: Long = 0L,
    val allowedDeadlineMillis: Long = 0L,
    val allowedStartElapsedRealtime: Long = -1L,
    val cooldownStartMillis: Long = 0L,
    val cooldownDeadlineMillis: Long = 0L,
    val cooldownStartElapsedRealtime: Long = -1L,
    val lastLaunchAttemptMillis: Long = 0L,
    val lastAccessGrantMillis: Long = 0L,
    val restorePolicy: CycleRestorePolicy = CycleRestorePolicy.RESTORE_SCHEDULE,

    // Legacy fields for DB / backward compatibility
    val cycleDurationMinutes: Int = allowedDurationMinutes,
    val cycleStartMillis: Long = allowedStartMillis,
    val cycleStartElapsedRealtime: Long = allowedStartElapsedRealtime,
    val blockedDeadlineMillis: Long = cooldownDeadlineMillis,
    val blockedStartElapsedRealtime: Long = cooldownStartElapsedRealtime,
    val durationSeconds: Long = allowedDurationMinutes * 60L,
    val windowStartMillis: Long = allowedStartMillis,
    val windowStartElapsedRealtime: Long = allowedStartElapsedRealtime,
    val windowExpiryMillis: Long = allowedDeadlineMillis
) {
    companion object {
        const val DEFAULT_ALLOWED_DURATION_MINUTES = 5
        const val DEFAULT_BLOCKED_DURATION_MINUTES = 5
        const val DEFAULT_DURATION_MINUTES = 5
        const val MIN_DURATION_MINUTES = 1
        const val MAX_DURATION_MINUTES = 1440

        /** Creates a disabled cycle state for an app. */
        fun createDefault(packageName: String): AppAccessCycle {
            return AppAccessCycle(
                packageName = packageName,
                isEnabled = false,
                currentState = CycleAccessState.DISABLED
            )
        }

        /** Creates an enabled cycle state initialized in READY_TO_USE state. */
        fun createEnabled(
            packageName: String,
            restrictionMode: RestrictionMode = RestrictionMode.MODE_B_USE_FIRST,
            allowedMinutes: Int = DEFAULT_ALLOWED_DURATION_MINUTES,
            blockedMinutes: Int = DEFAULT_BLOCKED_DURATION_MINUTES
        ): AppAccessCycle {
            val validAllowed = allowedMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
            val validBlocked = blockedMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
            val modeABlock = if (restrictionMode == RestrictionMode.MODE_A_BLOCK_FIRST) validBlocked else DEFAULT_BLOCKED_DURATION_MINUTES
            val modeAAllow = if (restrictionMode == RestrictionMode.MODE_A_BLOCK_FIRST) validAllowed else DEFAULT_ALLOWED_DURATION_MINUTES
            val modeBAllow = if (restrictionMode == RestrictionMode.MODE_B_USE_FIRST) validAllowed else DEFAULT_ALLOWED_DURATION_MINUTES
            val modeBBlock = if (restrictionMode == RestrictionMode.MODE_B_USE_FIRST) validBlocked else DEFAULT_BLOCKED_DURATION_MINUTES

            val activeAllowed = if (restrictionMode == RestrictionMode.MODE_A_BLOCK_FIRST) modeAAllow else modeBAllow
            val activeBlocked = if (restrictionMode == RestrictionMode.MODE_A_BLOCK_FIRST) modeABlock else modeBBlock

            return AppAccessCycle(
                packageName = packageName,
                isEnabled = true,
                restrictionMode = restrictionMode,
                currentState = CycleAccessState.READY_TO_USE,
                allowedDurationMinutes = activeAllowed,
                blockedDurationMinutes = activeBlocked,
                modeABlockMinutes = modeABlock,
                modeAAllowMinutes = modeAAllow,
                modeBAllowMinutes = modeBAllow,
                modeBBlockMinutes = modeBBlock,
                cycleDurationMinutes = activeAllowed,
                durationSeconds = activeAllowed * 60L
            )
        }

        /** Legacy overload */
        fun createEnabled(
            packageName: String,
            allowedMinutes: Int,
            blockedMinutes: Int
        ): AppAccessCycle = createEnabled(
            packageName = packageName,
            restrictionMode = RestrictionMode.MODE_B_USE_FIRST,
            allowedMinutes = allowedMinutes,
            blockedMinutes = blockedMinutes
        )

        /** Legacy overload */
        fun createEnabled(
            packageName: String,
            durationMinutes: Int
        ): AppAccessCycle = createEnabled(packageName, durationMinutes, durationMinutes)

        fun isValidDuration(minutes: Int): Boolean {
            return minutes in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES
        }

        fun createEnabled(
            packageName: String,
            mode: RestrictionMode,
            modeABlockMinutes: Int = DEFAULT_BLOCKED_DURATION_MINUTES,
            modeAAllowMinutes: Int = DEFAULT_ALLOWED_DURATION_MINUTES,
            modeBAllowMinutes: Int = DEFAULT_ALLOWED_DURATION_MINUTES,
            modeBBlockMinutes: Int = DEFAULT_BLOCKED_DURATION_MINUTES
        ): AppAccessCycle {
            val validAllowed = (if (mode == RestrictionMode.MODE_A_BLOCK_FIRST) modeAAllowMinutes else modeBAllowMinutes)
                .coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
            val validBlocked = (if (mode == RestrictionMode.MODE_A_BLOCK_FIRST) modeABlockMinutes else modeBBlockMinutes)
                .coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
            return AppAccessCycle(
                packageName = packageName,
                isEnabled = true,
                restrictionMode = mode,
                currentState = CycleAccessState.READY_TO_USE,
                allowedDurationMinutes = validAllowed,
                blockedDurationMinutes = validBlocked,
                modeABlockMinutes = modeABlockMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES),
                modeAAllowMinutes = modeAAllowMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES),
                modeBAllowMinutes = modeBAllowMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES),
                modeBBlockMinutes = modeBBlockMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES),
                cycleDurationMinutes = validAllowed,
                durationSeconds = validAllowed * 60L
            )
        }
    }

    /** Active Mode X duration: Block duration for Mode A; Allowed duration for Mode B. */
    val currentXMinutes: Int
        get() = when (restrictionMode) {
            RestrictionMode.MODE_A_BLOCK_FIRST -> modeABlockMinutes
            RestrictionMode.MODE_B_USE_FIRST -> modeBAllowMinutes
        }

    /** Active Mode Y duration: Allowed duration for Mode A; Cooldown duration for Mode B. */
    val currentYMinutes: Int
        get() = when (restrictionMode) {
            RestrictionMode.MODE_A_BLOCK_FIRST -> modeAAllowMinutes
            RestrictionMode.MODE_B_USE_FIRST -> modeBBlockMinutes
        }

    /** Duration of allowed window in milliseconds. */
    val allowedDurationMs: Long
        get() = allowedDurationMinutes * 60L * 1000L

    /** Duration of cooldown or block wait in milliseconds. */
    val blockedDurationMs: Long
        get() = blockedDurationMinutes * 60L * 1000L

    /** Legacy alias */
    val phaseDurationMs: Long
        get() = allowedDurationMs

    /**
     * Normalizes legacy enum values to the new state machine states.
     */
    fun normalizedState(): CycleAccessState = when (currentState) {
        CycleAccessState.LOCKED_IDLE -> CycleAccessState.READY_TO_USE
        CycleAccessState.TEMPORARILY_ALLOWED -> CycleAccessState.IN_USE_WINDOW
        CycleAccessState.RELOCKED -> CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT
        CycleAccessState.BLOCKED_WAIT -> {
            if (restrictionMode == RestrictionMode.MODE_B_USE_FIRST) CycleAccessState.COOLDOWN
            else CycleAccessState.BLOCKED_WAIT
        }
        else -> currentState
    }

    /**
     * Checks if the IN_USE_WINDOW (allowed phase) is currently active (not expired).
     * Uses both wall-clock and monotonic time checks for tamper resistance.
     */
    fun isAllowedPhaseActive(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Boolean {
        if (!isEnabled) return false
        if (normalizedState() != CycleAccessState.IN_USE_WINDOW) return false
        if (allowedStartMillis <= 0L || allowedDeadlineMillis <= 0L) return false

        // Wall-clock check
        if (currentTimeMillis >= allowedDeadlineMillis) return false
        if (currentTimeMillis < allowedStartMillis) return false

        // Monotonic check if started within the current boot cycle
        if (allowedStartElapsedRealtime > 0 && currentElapsedRealtime >= allowedStartElapsedRealtime) {
            val elapsedMs = currentElapsedRealtime - allowedStartElapsedRealtime
            if (elapsedMs >= allowedDurationMs) {
                return false
            }
        }

        return true
    }

    /**
     * Checks if the COOLDOWN phase (Mode B) or BLOCKED_WAIT phase (Mode A) is currently active.
     */
    fun isCooldownActive(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Boolean {
        if (!isEnabled) return false
        val state = normalizedState()
        if (state != CycleAccessState.COOLDOWN && state != CycleAccessState.BLOCKED_WAIT) return false
        if (cooldownStartMillis <= 0L || cooldownDeadlineMillis <= 0L) return false

        // Wall-clock check
        if (currentTimeMillis >= cooldownDeadlineMillis) return false
        if (currentTimeMillis < cooldownStartMillis) return false

        // Monotonic check if started within current boot cycle
        if (cooldownStartElapsedRealtime > 0 && currentElapsedRealtime >= cooldownStartElapsedRealtime) {
            val elapsedMs = currentElapsedRealtime - cooldownStartElapsedRealtime
            if (elapsedMs >= blockedDurationMs) {
                return false
            }
        }

        return true
    }

    /** Legacy alias for isCooldownActive / wait active */
    fun isBlockedPhaseActive(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Boolean = isCooldownActive(currentTimeMillis, currentElapsedRealtime)

    /**
     * Calculates remaining seconds of the IN_USE_WINDOW phase.
     */
    fun allowedRemainingSeconds(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Long {
        if (!isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) return 0L

        val wallClockRemaining = (allowedDeadlineMillis - currentTimeMillis) / 1000L

        if (allowedStartElapsedRealtime > 0 && currentElapsedRealtime >= allowedStartElapsedRealtime) {
            val monotonicRemaining = (allowedDurationMs - (currentElapsedRealtime - allowedStartElapsedRealtime)) / 1000L
            return minOf(wallClockRemaining, monotonicRemaining).coerceAtLeast(0L)
        }

        return wallClockRemaining.coerceAtLeast(0L)
    }

    /**
     * Calculates remaining seconds of the COOLDOWN or BLOCKED_WAIT phase.
     */
    fun cooldownRemainingSeconds(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Long {
        if (!isCooldownActive(currentTimeMillis, currentElapsedRealtime)) return 0L

        val wallClockRemaining = (cooldownDeadlineMillis - currentTimeMillis) / 1000L

        if (cooldownStartElapsedRealtime > 0 && currentElapsedRealtime >= cooldownStartElapsedRealtime) {
            val monotonicRemaining = (blockedDurationMs - (currentElapsedRealtime - cooldownStartElapsedRealtime)) / 1000L
            return minOf(wallClockRemaining, monotonicRemaining).coerceAtLeast(0L)
        }

        return wallClockRemaining.coerceAtLeast(0L)
    }

    /** Legacy alias for cooldownRemainingSeconds */
    fun blockedRemainingSeconds(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Long = cooldownRemainingSeconds(currentTimeMillis, currentElapsedRealtime)

    /**
     * Evaluates and returns the appropriate [CycleAccessState] for the given time.
     */
    fun evaluateCurrentState(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): CycleAccessState {
        if (!isEnabled) return CycleAccessState.DISABLED

        return when (restrictionMode) {
            RestrictionMode.MODE_A_BLOCK_FIRST -> {
                when (normalizedState()) {
                    CycleAccessState.DISABLED -> CycleAccessState.DISABLED
                    CycleAccessState.READY_TO_USE -> CycleAccessState.READY_TO_USE
                    CycleAccessState.BLOCKED_WAIT -> {
                        if (isBlockedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                            CycleAccessState.BLOCKED_WAIT
                        } else {
                            // Blocked phase expired -> automatically transitions to allowed phase!
                            CycleAccessState.IN_USE_WINDOW
                        }
                    }
                    CycleAccessState.IN_USE_WINDOW -> {
                        if (isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                            CycleAccessState.IN_USE_WINDOW
                        } else {
                            CycleAccessState.READY_TO_USE
                        }
                    }
                    else -> CycleAccessState.READY_TO_USE
                }
            }
            RestrictionMode.MODE_B_USE_FIRST -> {
                when (normalizedState()) {
                    CycleAccessState.DISABLED -> CycleAccessState.DISABLED
                    CycleAccessState.READY_TO_USE -> CycleAccessState.READY_TO_USE
                    CycleAccessState.IN_USE_WINDOW -> {
                        if (isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                            CycleAccessState.IN_USE_WINDOW
                        } else {
                            CycleAccessState.COOLDOWN
                        }
                    }
                    CycleAccessState.COOLDOWN -> {
                        if (isCooldownActive(currentTimeMillis, currentElapsedRealtime)) {
                            CycleAccessState.COOLDOWN
                        } else {
                            CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT
                        }
                    }
                    CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT -> {
                        CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT
                    }
                    else -> CycleAccessState.READY_TO_USE
                }
            }
        }
    }

    // === Legacy compatibility ===
    @Deprecated("Use isAllowedPhaseActive instead")
    fun isWindowActive(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Boolean = isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)

    @Deprecated("Use allowedRemainingSeconds instead")
    fun remainingSeconds(
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Long = allowedRemainingSeconds(currentTimeMillis, currentElapsedRealtime)
}
