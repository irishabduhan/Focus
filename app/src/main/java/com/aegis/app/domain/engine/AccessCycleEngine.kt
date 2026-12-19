package com.aegis.app.domain.engine

import android.os.SystemClock
import com.aegis.app.domain.model.AppAccessCycle
import com.aegis.app.domain.model.CycleAccessState
import com.aegis.app.domain.model.RestrictionMode

/**
 * Action taken by the [AccessCycleEngine] during an enforcement check or user action.
 */
enum class CycleAction {
    /** No state change required. */
    NONE,

    /** Access granted and allowed window started. */
    START_ALLOWED_WINDOW,

    /** Mode B: Allowed window expired; entered mandatory cooldown. */
    START_COOLDOWN,

    /** Mode B: Mandatory cooldown elapsed; transitioning to COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT. */
    COOLDOWN_EXPIRED_WAITING,

    /** Mode A: Launch attempt entered mandatory initial block/wait phase. */
    START_BLOCKED_PHASE,
    START_BLOCKED_WAIT,

    /** Mode A: Initial block/wait expired; automatically transitioning to allowed phase. */
    TRANSITION_TO_ALLOWED,

    /** Mode A: Allowed window expired; resetting to locked/idle state. */
    RESET_TO_LOCKED,
    END_ALLOWED_WINDOW,

    // Legacy alias
    RELOCK_EXPIRED
}

/**
 * Result of an evaluation step by [AccessCycleEngine].
 *
 * @property updatedCycle The new cycle state to persist, or null if no update was needed.
 * @property action The action taken during this step.
 */
data class CycleStepResult(
    val updatedCycle: AppAccessCycle?,
    val action: CycleAction
)

/**
 * Core engine governing both On-Demand Access Restriction Modes:
 *
 * 1. Mode A: Block First, Then Allow
 *    - User attempts launch -> blocked for X minutes (BLOCKED_WAIT).
 *    - After X minutes -> automatically transitions to allowed for Y minutes (IN_USE_WINDOW).
 *    - When Y expires -> app is blocked again (READY_TO_USE).
 *
 * 2. Mode B: Allow First, Then Block Until the Next Attempt
 *    - User attempts launch -> allowed immediately for X minutes (IN_USE_WINDOW).
 *    - When X expires -> blocked for Y minutes (COOLDOWN).
 *    - After Y expires -> remains blocked until next attempt (COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT).
 *    - Next attempt -> grants access for X minutes and repeats cycle.
 */
class AccessCycleEngine {

    /**
     * Evaluates the cycle state during enforcement.
     *
     * @param packageName The package name being inspected.
     * @param currentCycle The current persisted [AppAccessCycle] for this package, or null.
     * @param isForeground Whether this package is currently in the foreground.
     * @param isAegisForeground Whether Aegis (e.g. blocking screen) is currently in the foreground.
     * @param currentTimeMillis Wall-clock time in milliseconds.
     * @param currentElapsedRealtime Monotonic clock elapsed realtime in milliseconds.
     * @return A [CycleStepResult] indicating whether the cycle state changed.
     */
    fun handleEnforcementStep(
        packageName: String,
        currentCycle: AppAccessCycle?,
        isForeground: Boolean,
        isAegisForeground: Boolean = false,
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): CycleStepResult {
        if (currentCycle == null || !currentCycle.isEnabled) {
            return CycleStepResult(null, CycleAction.NONE)
        }

        return when (currentCycle.restrictionMode) {
            RestrictionMode.MODE_A_BLOCK_FIRST -> {
                if (isForeground) {
                    handleForegroundModeA(currentCycle, currentTimeMillis, currentElapsedRealtime)
                } else {
                    handleBackgroundModeA(currentCycle, currentTimeMillis, currentElapsedRealtime)
                }
            }
            RestrictionMode.MODE_B_USE_FIRST -> {
                if (isForeground) {
                    handleForegroundModeB(currentCycle, currentTimeMillis, currentElapsedRealtime)
                } else {
                    handleBackgroundModeB(currentCycle, isAegisForeground, currentTimeMillis, currentElapsedRealtime)
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // MODE A: BLOCK FIRST, THEN ALLOW
    // ─────────────────────────────────────────────────────────────────────────

    private fun handleForegroundModeA(
        cycle: AppAccessCycle,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): CycleStepResult {
        return when (cycle.normalizedState()) {
            CycleAccessState.READY_TO_USE,
            CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT -> {
                // Launch attempt on Mode A app:
                // Block access immediately for X minutes (BLOCKED_WAIT)
                val xMs = cycle.modeABlockMinutes * 60L * 1000L
                val startedBlock = cycle.copy(
                    currentState = CycleAccessState.BLOCKED_WAIT,
                    cooldownStartMillis = currentTimeMillis,
                    cooldownDeadlineMillis = currentTimeMillis + xMs,
                    cooldownStartElapsedRealtime = currentElapsedRealtime,
                    blockedDeadlineMillis = currentTimeMillis + xMs,
                    blockedStartElapsedRealtime = currentElapsedRealtime,
                    allowedStartMillis = 0L,
                    allowedDeadlineMillis = 0L,
                    allowedStartElapsedRealtime = -1L,
                    lastLaunchAttemptMillis = currentTimeMillis,
                    cycleStartMillis = currentTimeMillis,
                    cycleStartElapsedRealtime = currentElapsedRealtime
                )
                CycleStepResult(startedBlock, CycleAction.START_BLOCKED_WAIT)
            }

            CycleAccessState.BLOCKED_WAIT -> {
                if (cycle.isBlockedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Still in initial block wait. App remains blocked.
                    // Retrying does NOT reset or extend X.
                    CycleStepResult(null, CycleAction.NONE)
                } else {
                    // Initial block wait X has elapsed!
                    // Mode A automatically transitions to allowed phase for Y minutes.
                    val yMs = cycle.modeAAllowMinutes * 60L * 1000L
                    val allowed = cycle.copy(
                        currentState = CycleAccessState.IN_USE_WINDOW,
                        allowedStartMillis = currentTimeMillis,
                        allowedDeadlineMillis = currentTimeMillis + yMs,
                        allowedStartElapsedRealtime = currentElapsedRealtime,
                        cooldownStartMillis = 0L,
                        cooldownDeadlineMillis = 0L,
                        cooldownStartElapsedRealtime = -1L,
                        blockedDeadlineMillis = 0L,
                        blockedStartElapsedRealtime = -1L,
                        lastLaunchAttemptMillis = currentTimeMillis,
                        lastAccessGrantMillis = currentTimeMillis,
                        cycleStartMillis = currentTimeMillis,
                        cycleStartElapsedRealtime = currentElapsedRealtime,
                        windowStartMillis = currentTimeMillis,
                        windowStartElapsedRealtime = currentElapsedRealtime,
                        windowExpiryMillis = currentTimeMillis + yMs
                    )
                    CycleStepResult(allowed, CycleAction.TRANSITION_TO_ALLOWED)
                }
            }

            CycleAccessState.IN_USE_WINDOW -> {
                if (cycle.isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Allowed phase Y is active. Access is permitted.
                    CycleStepResult(null, CycleAction.NONE)
                } else {
                    // Y has expired! Block the app again and reset to READY_TO_USE.
                    // Next attempt will trigger a new Mode A cycle (Block for X -> Allow for Y).
                    val reset = cycle.copy(
                        currentState = CycleAccessState.READY_TO_USE,
                        allowedStartMillis = 0L,
                        allowedDeadlineMillis = 0L,
                        allowedStartElapsedRealtime = -1L,
                        cooldownStartMillis = 0L,
                        cooldownDeadlineMillis = 0L,
                        cooldownStartElapsedRealtime = -1L,
                        blockedDeadlineMillis = 0L,
                        blockedStartElapsedRealtime = -1L,
                        lastLaunchAttemptMillis = currentTimeMillis
                    )
                    CycleStepResult(reset, CycleAction.END_ALLOWED_WINDOW)
                }
            }

            CycleAccessState.COOLDOWN -> {
                // If lingering from previous mode, normalize to BLOCKED_WAIT or READY_TO_USE
                if (cycle.isCooldownActive(currentTimeMillis, currentElapsedRealtime)) {
                    CycleStepResult(null, CycleAction.NONE)
                } else {
                    val reset = cycle.copy(currentState = CycleAccessState.READY_TO_USE)
                    CycleStepResult(reset, CycleAction.RESET_TO_LOCKED)
                }
            }

            CycleAccessState.DISABLED -> CycleStepResult(null, CycleAction.NONE)
            else -> CycleStepResult(null, CycleAction.NONE)
        }
    }

    private fun handleBackgroundModeA(
        cycle: AppAccessCycle,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): CycleStepResult {
        return when (cycle.normalizedState()) {
            CycleAccessState.BLOCKED_WAIT -> {
                if (!cycle.isBlockedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // X expired in background! Mode A automatically transitions to allowed phase.
                    val yMs = cycle.modeAAllowMinutes * 60L * 1000L
                    val blockEnd = if (cycle.cooldownDeadlineMillis > 0L) cycle.cooldownDeadlineMillis else currentTimeMillis
                    val windowEnd = blockEnd + yMs

                    if (currentTimeMillis < windowEnd) {
                        // Still within the allowed window Y
                        val elapsedInAllowed = (currentTimeMillis - blockEnd).coerceAtLeast(0L)
                        val transition = cycle.copy(
                            currentState = CycleAccessState.IN_USE_WINDOW,
                            allowedStartMillis = blockEnd,
                            allowedDeadlineMillis = windowEnd,
                            allowedStartElapsedRealtime = currentElapsedRealtime - elapsedInAllowed,
                            cooldownStartMillis = 0L,
                            cooldownDeadlineMillis = 0L,
                            cooldownStartElapsedRealtime = -1L,
                            blockedDeadlineMillis = 0L,
                            blockedStartElapsedRealtime = -1L,
                            lastAccessGrantMillis = blockEnd,
                            windowStartMillis = blockEnd,
                            windowStartElapsedRealtime = currentElapsedRealtime - elapsedInAllowed,
                            windowExpiryMillis = windowEnd
                        )
                        CycleStepResult(transition, CycleAction.TRANSITION_TO_ALLOWED)
                    } else {
                        // Both X and Y expired while in background. Reset to READY_TO_USE.
                        val reset = cycle.copy(
                            currentState = CycleAccessState.READY_TO_USE,
                            allowedStartMillis = 0L,
                            allowedDeadlineMillis = 0L,
                            allowedStartElapsedRealtime = -1L,
                            cooldownStartMillis = 0L,
                            cooldownDeadlineMillis = 0L,
                            cooldownStartElapsedRealtime = -1L
                        )
                        CycleStepResult(reset, CycleAction.RESET_TO_LOCKED)
                    }
                } else {
                    CycleStepResult(null, CycleAction.NONE)
                }
            }

            CycleAccessState.IN_USE_WINDOW -> {
                if (!cycle.isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Allowed phase Y expired while in background. Block app again.
                    val reset = cycle.copy(
                        currentState = CycleAccessState.READY_TO_USE,
                        allowedStartMillis = 0L,
                        allowedDeadlineMillis = 0L,
                        allowedStartElapsedRealtime = -1L,
                        cooldownStartMillis = 0L,
                        cooldownDeadlineMillis = 0L,
                        cooldownStartElapsedRealtime = -1L
                    )
                    CycleStepResult(reset, CycleAction.END_ALLOWED_WINDOW)
                } else {
                    CycleStepResult(null, CycleAction.NONE)
                }
            }

            CycleAccessState.READY_TO_USE,
            CycleAccessState.DISABLED -> CycleStepResult(null, CycleAction.NONE)
            else -> CycleStepResult(null, CycleAction.NONE)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // MODE B: ALLOW FIRST, THEN BLOCK UNTIL NEXT ATTEMPT
    // ─────────────────────────────────────────────────────────────────────────

    private fun handleForegroundModeB(
        cycle: AppAccessCycle,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): CycleStepResult {
        return when (cycle.normalizedState()) {
            CycleAccessState.READY_TO_USE -> {
                // Genuine launch attempt on an eligible app:
                // 1. Allow the app to open immediately
                // 2. Enter IN_USE_WINDOW
                // 3. Start the X-duration timer
                val xMs = cycle.allowedDurationMs
                val started = cycle.copy(
                    currentState = CycleAccessState.IN_USE_WINDOW,
                    allowedStartMillis = currentTimeMillis,
                    allowedDeadlineMillis = currentTimeMillis + xMs,
                    allowedStartElapsedRealtime = currentElapsedRealtime,
                    cooldownStartMillis = 0L,
                    cooldownDeadlineMillis = 0L,
                    cooldownStartElapsedRealtime = -1L,
                    lastLaunchAttemptMillis = currentTimeMillis,
                    lastAccessGrantMillis = currentTimeMillis,
                    cycleStartMillis = currentTimeMillis,
                    cycleStartElapsedRealtime = currentElapsedRealtime,
                    windowStartMillis = currentTimeMillis,
                    windowStartElapsedRealtime = currentElapsedRealtime,
                    windowExpiryMillis = currentTimeMillis + xMs
                )
                CycleStepResult(started, CycleAction.START_ALLOWED_WINDOW)
            }

            CycleAccessState.IN_USE_WINDOW -> {
                if (cycle.isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // App is actively permitted. Repeated checks must NOT extend or reset X.
                    CycleStepResult(null, CycleAction.NONE)
                } else {
                    // X has expired while app is in foreground!
                    // Actively restrict target app and transition to COOLDOWN.
                    val yMs = cycle.blockedDurationMs
                    val cooldown = cycle.copy(
                        currentState = CycleAccessState.COOLDOWN,
                        cooldownStartMillis = currentTimeMillis,
                        cooldownDeadlineMillis = currentTimeMillis + yMs,
                        cooldownStartElapsedRealtime = currentElapsedRealtime,
                        lastLaunchAttemptMillis = currentTimeMillis,
                        blockedDeadlineMillis = currentTimeMillis + yMs,
                        blockedStartElapsedRealtime = currentElapsedRealtime
                    )
                    CycleStepResult(cooldown, CycleAction.START_COOLDOWN)
                }
            }

            CycleAccessState.COOLDOWN -> {
                if (cycle.isCooldownActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Still in cooldown. App remains blocked.
                    // Retrying does NOT reset, shorten, or extend Y.
                    val updated = if (cycle.lastLaunchAttemptMillis != currentTimeMillis) {
                        cycle.copy(lastLaunchAttemptMillis = currentTimeMillis)
                    } else null
                    CycleStepResult(updated, CycleAction.NONE)
                } else {
                    // Cooldown has completely elapsed and user made a new launch attempt!
                    // Grant access immediately, start new X window, enter IN_USE_WINDOW.
                    val xMs = cycle.allowedDurationMs
                    val nextWindow = cycle.copy(
                        currentState = CycleAccessState.IN_USE_WINDOW,
                        allowedStartMillis = currentTimeMillis,
                        allowedDeadlineMillis = currentTimeMillis + xMs,
                        allowedStartElapsedRealtime = currentElapsedRealtime,
                        cooldownStartMillis = 0L,
                        cooldownDeadlineMillis = 0L,
                        cooldownStartElapsedRealtime = -1L,
                        lastLaunchAttemptMillis = currentTimeMillis,
                        lastAccessGrantMillis = currentTimeMillis,
                        cycleStartMillis = currentTimeMillis,
                        cycleStartElapsedRealtime = currentElapsedRealtime,
                        windowStartMillis = currentTimeMillis,
                        windowStartElapsedRealtime = currentElapsedRealtime,
                        windowExpiryMillis = currentTimeMillis + xMs
                    )
                    CycleStepResult(nextWindow, CycleAction.START_ALLOWED_WINDOW)
                }
            }

            CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT -> {
                // New genuine attempt made after cooldown had elapsed!
                val xMs = cycle.allowedDurationMs
                val started = cycle.copy(
                    currentState = CycleAccessState.IN_USE_WINDOW,
                    allowedStartMillis = currentTimeMillis,
                    allowedDeadlineMillis = currentTimeMillis + xMs,
                    allowedStartElapsedRealtime = currentElapsedRealtime,
                    cooldownStartMillis = 0L,
                    cooldownDeadlineMillis = 0L,
                    cooldownStartElapsedRealtime = -1L,
                    lastLaunchAttemptMillis = currentTimeMillis,
                    lastAccessGrantMillis = currentTimeMillis,
                    cycleStartMillis = currentTimeMillis,
                    cycleStartElapsedRealtime = currentElapsedRealtime,
                    windowStartMillis = currentTimeMillis,
                    windowStartElapsedRealtime = currentElapsedRealtime,
                    windowExpiryMillis = currentTimeMillis + xMs
                )
                CycleStepResult(started, CycleAction.START_ALLOWED_WINDOW)
            }

            CycleAccessState.DISABLED -> CycleStepResult(null, CycleAction.NONE)
            else -> CycleStepResult(null, CycleAction.NONE)
        }
    }

    private fun handleBackgroundModeB(
        cycle: AppAccessCycle,
        isAegisForeground: Boolean,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): CycleStepResult {
        return when (cycle.normalizedState()) {
            CycleAccessState.IN_USE_WINDOW -> {
                if (!cycle.isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    val yMs = cycle.blockedDurationMs
                    val cooldown = cycle.copy(
                        currentState = CycleAccessState.COOLDOWN,
                        cooldownStartMillis = currentTimeMillis,
                        cooldownDeadlineMillis = currentTimeMillis + yMs,
                        cooldownStartElapsedRealtime = currentElapsedRealtime,
                        blockedDeadlineMillis = currentTimeMillis + yMs,
                        blockedStartElapsedRealtime = currentElapsedRealtime
                    )
                    CycleStepResult(cooldown, CycleAction.START_COOLDOWN)
                } else {
                    CycleStepResult(null, CycleAction.NONE)
                }
            }

            CycleAccessState.COOLDOWN -> {
                if (!cycle.isCooldownActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Entire Y duration has elapsed!
                    // Transition to COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT.
                    // Keep app inaccessible until user makes a new genuine attempt.
                    val waiting = cycle.copy(
                        currentState = CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT
                    )
                    CycleStepResult(waiting, CycleAction.COOLDOWN_EXPIRED_WAITING)
                } else {
                    CycleStepResult(null, CycleAction.NONE)
                }
            }

            CycleAccessState.READY_TO_USE,
            CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT,
            CycleAccessState.DISABLED -> CycleStepResult(null, CycleAction.NONE)
            else -> CycleStepResult(null, CycleAction.NONE)
        }
    }

    /**
     * Re-evaluates a cycle upon Aegis start, process recovery, or device reboot.
     * Ensures rebooting does not grant unintended access or bypass active cooldown/block.
     * Fails closed safely.
     */
    fun evaluateOnStartupOrReboot(
        currentCycle: AppAccessCycle,
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): AppAccessCycle {
        if (!currentCycle.isEnabled) return currentCycle

        return when (currentCycle.restrictionMode) {
            RestrictionMode.MODE_A_BLOCK_FIRST -> {
                evaluateOnStartupOrRebootModeA(currentCycle, currentTimeMillis, currentElapsedRealtime)
            }
            RestrictionMode.MODE_B_USE_FIRST -> {
                evaluateOnStartupOrRebootModeB(currentCycle, currentTimeMillis, currentElapsedRealtime)
            }
        }
    }

    private fun evaluateOnStartupOrRebootModeA(
        currentCycle: AppAccessCycle,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): AppAccessCycle {
        return when (currentCycle.normalizedState()) {
            CycleAccessState.BLOCKED_WAIT -> {
                if (currentTimeMillis < currentCycle.cooldownDeadlineMillis &&
                    currentTimeMillis >= currentCycle.cooldownStartMillis &&
                    currentCycle.cooldownStartMillis > 0L
                ) {
                    // Still in initial wait phase! Re-anchor monotonic reference safely.
                    val elapsedInBlock = (currentTimeMillis - currentCycle.cooldownStartMillis).coerceAtLeast(0L)
                    currentCycle.copy(
                        currentState = CycleAccessState.BLOCKED_WAIT,
                        cooldownStartElapsedRealtime = currentElapsedRealtime - elapsedInBlock,
                        blockedStartElapsedRealtime = currentElapsedRealtime - elapsedInBlock
                    )
                } else {
                    // Block phase X expired during downtime.
                    // Check if Y allowed window is still currently active.
                    val blockEnd = currentCycle.cooldownDeadlineMillis
                    val yMs = currentCycle.modeAAllowMinutes * 60L * 1000L
                    val allowEnd = blockEnd + yMs

                    if (currentTimeMillis < allowEnd && currentTimeMillis >= blockEnd && blockEnd > 0L) {
                        // Recover into permitted allowed window
                        val elapsedInAllowed = (currentTimeMillis - blockEnd).coerceAtLeast(0L)
                        currentCycle.copy(
                            currentState = CycleAccessState.IN_USE_WINDOW,
                            allowedStartMillis = blockEnd,
                            allowedDeadlineMillis = allowEnd,
                            allowedStartElapsedRealtime = currentElapsedRealtime - elapsedInAllowed,
                            cooldownStartMillis = 0L,
                            cooldownDeadlineMillis = 0L,
                            cooldownStartElapsedRealtime = -1L
                        )
                    } else {
                        // Both X and Y expired during downtime. Fail closed to READY_TO_USE.
                        currentCycle.copy(
                            currentState = CycleAccessState.READY_TO_USE,
                            allowedStartMillis = 0L,
                            allowedDeadlineMillis = 0L,
                            cooldownStartMillis = 0L,
                            cooldownDeadlineMillis = 0L
                        )
                    }
                }
            }

            CycleAccessState.IN_USE_WINDOW -> {
                if (currentTimeMillis < currentCycle.allowedDeadlineMillis &&
                    currentTimeMillis >= currentCycle.allowedStartMillis &&
                    currentCycle.allowedStartMillis > 0L
                ) {
                    val elapsedInAllowed = (currentTimeMillis - currentCycle.allowedStartMillis).coerceAtLeast(0L)
                    currentCycle.copy(
                        currentState = CycleAccessState.IN_USE_WINDOW,
                        allowedStartElapsedRealtime = currentElapsedRealtime - elapsedInAllowed
                    )
                } else {
                    // Allowed window expired during reboot. Fails closed to READY_TO_USE.
                    currentCycle.copy(
                        currentState = CycleAccessState.READY_TO_USE,
                        allowedStartMillis = 0L,
                        allowedDeadlineMillis = 0L
                    )
                }
            }

            CycleAccessState.READY_TO_USE -> currentCycle.copy(currentState = CycleAccessState.READY_TO_USE)
            CycleAccessState.DISABLED -> currentCycle
            else -> currentCycle.copy(currentState = CycleAccessState.READY_TO_USE)
        }
    }

    private fun evaluateOnStartupOrRebootModeB(
        currentCycle: AppAccessCycle,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): AppAccessCycle {
        return when (currentCycle.normalizedState()) {
            CycleAccessState.IN_USE_WINDOW -> {
                if (currentTimeMillis < currentCycle.allowedDeadlineMillis &&
                    currentTimeMillis >= currentCycle.allowedStartMillis &&
                    currentCycle.allowedStartMillis > 0L
                ) {
                    val elapsedInAllowed = (currentTimeMillis - currentCycle.allowedStartMillis).coerceAtLeast(0L)
                    currentCycle.copy(
                        currentState = CycleAccessState.IN_USE_WINDOW,
                        allowedStartElapsedRealtime = currentElapsedRealtime - elapsedInAllowed
                    )
                } else {
                    // Allowed window X expired during downtime/reboot.
                    val cooldownStart = if (currentCycle.allowedDeadlineMillis > 0L) {
                        currentCycle.allowedDeadlineMillis
                    } else currentTimeMillis

                    val cooldownEnd = cooldownStart + currentCycle.blockedDurationMs
                    if (currentTimeMillis < cooldownEnd && currentTimeMillis >= cooldownStart) {
                        val elapsedInCooldown = (currentTimeMillis - cooldownStart).coerceAtLeast(0L)
                        currentCycle.copy(
                            currentState = CycleAccessState.COOLDOWN,
                            cooldownStartMillis = cooldownStart,
                            cooldownDeadlineMillis = cooldownEnd,
                            cooldownStartElapsedRealtime = currentElapsedRealtime - elapsedInCooldown,
                            blockedDeadlineMillis = cooldownEnd,
                            blockedStartElapsedRealtime = currentElapsedRealtime - elapsedInCooldown
                        )
                    } else {
                        currentCycle.copy(
                            currentState = CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT
                        )
                    }
                }
            }

            CycleAccessState.COOLDOWN -> {
                if (currentTimeMillis < currentCycle.cooldownDeadlineMillis &&
                    currentTimeMillis >= currentCycle.cooldownStartMillis &&
                    currentCycle.cooldownStartMillis > 0L
                ) {
                    val elapsedInCooldown = (currentTimeMillis - currentCycle.cooldownStartMillis).coerceAtLeast(0L)
                    currentCycle.copy(
                        currentState = CycleAccessState.COOLDOWN,
                        cooldownStartElapsedRealtime = currentElapsedRealtime - elapsedInCooldown,
                        blockedStartElapsedRealtime = currentElapsedRealtime - elapsedInCooldown
                    )
                } else {
                    currentCycle.copy(
                        currentState = CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT
                    )
                }
            }

            CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT -> {
                currentCycle.copy(currentState = CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT)
            }

            CycleAccessState.READY_TO_USE -> {
                currentCycle.copy(currentState = CycleAccessState.READY_TO_USE)
            }

            CycleAccessState.DISABLED -> currentCycle
            else -> currentCycle.copy(currentState = CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT)
        }
    }
}
