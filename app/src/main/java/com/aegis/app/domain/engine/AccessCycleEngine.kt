package com.aegis.app.domain.engine

import android.os.SystemClock
import com.aegis.app.domain.model.AppAccessCycle
import com.aegis.app.domain.model.CycleAccessState

/**
 * Action taken by the [AccessCycleEngine] during an enforcement check or user action.
 */
enum class CycleAction {
    /** No state change required. */
    NONE,

    /** A new Block–Then–Allow cycle has been started (launch attempt detected). Enters BLOCKED_WAIT. */
    START_BLOCKED_PHASE,

    /** The blocked phase has expired and the allowed phase has begun. */
    TRANSITION_TO_ALLOWED,

    /** The allowed phase has expired. The app is relocked. */
    RELOCK_EXPIRED,

    /** The user has exited the relocked app; the state is reset to LOCKED_IDLE. */
    RESET_TO_LOCKED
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
 * Core engine governing the Block–Then–Allow Access Cycle mode.
 *
 * For each restricted app with a configured duration D (in minutes):
 *
 *   LOCKED_IDLE ──(genuine launch attempt)──> BLOCKED_WAIT (D minutes)
 *   BLOCKED_WAIT ──(D minutes expire)──> TEMPORARILY_ALLOWED (D minutes)
 *   TEMPORARILY_ALLOWED ──(D minutes expire)──> RELOCKED
 *   RELOCKED ──(app leaves foreground)──> LOCKED_IDLE
 *
 * The engine enforces:
 * - Launch attempts during BLOCKED_WAIT do NOT restart the timer.
 * - Launch attempts during TEMPORARILY_ALLOWED do NOT extend the timer.
 * - Only after a full cycle completes and the user exits can a new cycle begin.
 * - Each app has its own independent cycle.
 */
class AccessCycleEngine {

    /**
     * Evaluates the cycle state during enforcement.
     *
     * @param packageName The package name being inspected.
     * @param currentCycle The current persisted [AppAccessCycle] for this package, or null.
     * @param isForeground Whether this package is currently in the foreground.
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

        if (isForeground) {
            return handleForeground(currentCycle, currentTimeMillis, currentElapsedRealtime)
        } else {
            return handleBackground(currentCycle, isAegisForeground, currentTimeMillis, currentElapsedRealtime)
        }
    }

    private fun handleForeground(
        cycle: AppAccessCycle,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): CycleStepResult {
        return when (cycle.currentState) {
            CycleAccessState.LOCKED_IDLE -> {
                // Genuine launch attempt detected! Start BLOCKED_WAIT phase.
                val phaseDurationMs = cycle.phaseDurationMs
                val started = cycle.copy(
                    currentState = CycleAccessState.BLOCKED_WAIT,
                    cycleStartMillis = currentTimeMillis,
                    cycleStartElapsedRealtime = currentElapsedRealtime,
                    blockedDeadlineMillis = currentTimeMillis + phaseDurationMs,
                    allowedDeadlineMillis = currentTimeMillis + (phaseDurationMs * 2),
                    blockedStartElapsedRealtime = currentElapsedRealtime,
                    allowedStartElapsedRealtime = -1L,
                    lastLaunchAttemptMillis = currentTimeMillis
                )
                CycleStepResult(started, CycleAction.START_BLOCKED_PHASE)
            }

            CycleAccessState.BLOCKED_WAIT -> {
                if (cycle.isBlockedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Still in blocked phase — do not restart or extend.
                    // The blocking screen should be showing.
                    CycleStepResult(null, CycleAction.NONE)
                } else {
                    // Blocked phase has expired → transition to TEMPORARILY_ALLOWED.
                    val transitioned = cycle.copy(
                        currentState = CycleAccessState.TEMPORARILY_ALLOWED,
                        allowedStartElapsedRealtime = currentElapsedRealtime,
                        // Recalculate allowed deadline from now (monotonic accuracy)
                        allowedDeadlineMillis = currentTimeMillis + cycle.phaseDurationMs
                    )
                    CycleStepResult(transitioned, CycleAction.TRANSITION_TO_ALLOWED)
                }
            }

            CycleAccessState.TEMPORARILY_ALLOWED -> {
                if (cycle.isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Allowed phase is still valid and running. Do not extend.
                    CycleStepResult(null, CycleAction.NONE)
                } else {
                    // Allowed phase has expired while app is in foreground! Relock.
                    val relocked = cycle.copy(
                        currentState = CycleAccessState.RELOCKED
                    )
                    CycleStepResult(relocked, CycleAction.RELOCK_EXPIRED)
                }
            }

            CycleAccessState.RELOCKED -> {
                // App is relocked and still in the foreground (blocking screen is showing).
                CycleStepResult(null, CycleAction.NONE)
            }

            CycleAccessState.DISABLED -> {
                CycleStepResult(null, CycleAction.NONE)
            }
        }
    }

    private fun handleBackground(
        cycle: AppAccessCycle,
        isAegisForeground: Boolean,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ): CycleStepResult {
        return when (cycle.currentState) {
            CycleAccessState.RELOCKED -> {
                // If Aegis (blocking screen) is currently in the foreground, maintain RELOCKED state
                // so dismissing or going back does not reset the state before leaving the app
                if (isAegisForeground) {
                    CycleStepResult(null, CycleAction.NONE)
                } else {
                    // User has exited to home screen or another application. Reset to LOCKED_IDLE for the next cycle.
                    val primed = cycle.copy(
                        currentState = CycleAccessState.LOCKED_IDLE
                    )
                    CycleStepResult(primed, CycleAction.RESET_TO_LOCKED)
                }
            }

            CycleAccessState.BLOCKED_WAIT -> {
                // User left while blocked (went home). Check if blocked phase expired.
                if (!cycle.isBlockedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Blocked phase expired while user was away → transition to allowed.
                    val transitioned = cycle.copy(
                        currentState = CycleAccessState.TEMPORARILY_ALLOWED,
                        allowedStartElapsedRealtime = currentElapsedRealtime,
                        allowedDeadlineMillis = currentTimeMillis + cycle.phaseDurationMs
                    )
                    CycleStepResult(transitioned, CycleAction.TRANSITION_TO_ALLOWED)
                } else {
                    // Still in blocked phase, user just left. Keep blocking.
                    CycleStepResult(null, CycleAction.NONE)
                }
            }

            CycleAccessState.TEMPORARILY_ALLOWED -> {
                // User is away during allowed phase. Check if it expired.
                if (!cycle.isAllowedPhaseActive(currentTimeMillis, currentElapsedRealtime)) {
                    // Allowed phase expired while user was away → go to LOCKED_IDLE
                    // (since they already left, skip RELOCKED)
                    val primed = cycle.copy(
                        currentState = CycleAccessState.LOCKED_IDLE
                    )
                    CycleStepResult(primed, CycleAction.RESET_TO_LOCKED)
                } else {
                    CycleStepResult(null, CycleAction.NONE)
                }
            }

            CycleAccessState.LOCKED_IDLE,
            CycleAccessState.DISABLED -> {
                CycleStepResult(null, CycleAction.NONE)
            }
        }
    }

    /**
     * Re-evaluates a cycle upon Aegis start or device reboot.
     * Ensures rebooting does not grant an unintended unlock or reset an active cycle.
     * Fails closed: if state is ambiguous, defaults to LOCKED_IDLE (blocked).
     */
    fun evaluateOnStartupOrReboot(
        currentCycle: AppAccessCycle,
        currentTimeMillis: Long = System.currentTimeMillis(),
        currentElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): AppAccessCycle {
        if (!currentCycle.isEnabled) return currentCycle

        return when (currentCycle.currentState) {
            CycleAccessState.BLOCKED_WAIT -> {
                // Check if the blocked phase is still valid using wall-clock
                if (currentTimeMillis < currentCycle.blockedDeadlineMillis &&
                    currentTimeMillis >= currentCycle.cycleStartMillis
                ) {
                    // Still in blocked phase. Update monotonic reference.
                    currentCycle.copy(
                        blockedStartElapsedRealtime = currentElapsedRealtime -
                            (currentTimeMillis - currentCycle.cycleStartMillis)
                    )
                } else if (currentTimeMillis >= currentCycle.blockedDeadlineMillis &&
                    currentTimeMillis < currentCycle.allowedDeadlineMillis
                ) {
                    // Blocked phase expired during downtime, now in allowed phase.
                    // Recalculate allowed deadline with remaining time.
                    val remainingAllowedMs = currentCycle.allowedDeadlineMillis - currentTimeMillis
                    currentCycle.copy(
                        currentState = CycleAccessState.TEMPORARILY_ALLOWED,
                        allowedStartElapsedRealtime = currentElapsedRealtime,
                        allowedDeadlineMillis = currentTimeMillis + remainingAllowedMs.coerceAtLeast(0L)
                    )
                } else {
                    // Full cycle expired during downtime → reset to LOCKED_IDLE
                    currentCycle.copy(currentState = CycleAccessState.LOCKED_IDLE)
                }
            }

            CycleAccessState.TEMPORARILY_ALLOWED -> {
                // Check if allowed phase is still valid using wall-clock
                if (currentTimeMillis < currentCycle.allowedDeadlineMillis &&
                    currentTimeMillis >= currentCycle.blockedDeadlineMillis
                ) {
                    // Still in allowed phase. Update monotonic reference.
                    val elapsedInAllowed = currentTimeMillis - currentCycle.blockedDeadlineMillis
                    currentCycle.copy(
                        allowedStartElapsedRealtime = currentElapsedRealtime - elapsedInAllowed
                    )
                } else {
                    // Allowed phase expired during downtime / reboot → reset to LOCKED_IDLE
                    currentCycle.copy(currentState = CycleAccessState.LOCKED_IDLE)
                }
            }

            CycleAccessState.RELOCKED -> {
                // Device restarted while relocked → reset to LOCKED_IDLE
                currentCycle.copy(currentState = CycleAccessState.LOCKED_IDLE)
            }

            CycleAccessState.LOCKED_IDLE,
            CycleAccessState.DISABLED -> currentCycle
        }
    }
}
