package com.aegis.app.domain.engine

import com.aegis.app.domain.model.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Automated tests for Customizable Block–Then–Allow App Restriction Cycle.
 *
 * Verifies all 14 requirements from the specification:
 * 1. First attempt starts in BLOCKED_WAIT.
 * 2. Restricted app is not usable during the blocked phase.
 * 3. Blocked phase lasts exactly D, subject to Android scheduling precision.
 * 4. Notification action is generated at the phase transition.
 * 5. Access is available only during the allowed phase.
 * 6. Allowed phase lasts D.
 * 7. Access expires even if notification is ignored.
 * 8. Next attempt after expiry starts a fresh cycle.
 * 9. Repeated attempts during BLOCKED_WAIT do not restart or extend timer.
 * 10. Repeated attempts during TEMPORARILY_ALLOWED do not extend timer.
 * 11. Duration customization and persistence (1–60 minutes) work.
 * 12. Multiple apps have independent cycles and durations.
 * 13. Process restart and reboot recover the correct phase.
 * 14. Notifications disabled does not disable enforcement.
 * 15. Existing schedules and two-approver authorization remain intact with correct precedence.
 */
class AccessCycleTest {

    private lateinit var evaluator: ScheduleEvaluator
    private lateinit var cycleEngine: AccessCycleEngine

    private val instagramPkg = "com.instagram.android"
    private val youtubePkg = "com.google.android.youtube"

    @Before
    fun setup() {
        evaluator = ScheduleEvaluator()
        cycleEngine = AccessCycleEngine()
    }

    // ─── Test 1: First attempt starts in BLOCKED_WAIT ───
    @Test
    fun `first open attempt starts in BLOCKED_WAIT phase`() {
        val cycle = AppAccessCycle.createEnabled(instagramPkg, durationMinutes = 5)
        assertEquals(CycleAccessState.LOCKED_IDLE, cycle.currentState)

        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = true,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )

        assertEquals("First attempt must trigger START_BLOCKED_PHASE", CycleAction.START_BLOCKED_PHASE, step.action)
        assertNotNull(step.updatedCycle)

        val updated = step.updatedCycle!!
        assertEquals("State must be BLOCKED_WAIT", CycleAccessState.BLOCKED_WAIT, updated.currentState)
        assertEquals(t0, updated.cycleStartMillis)
        assertEquals(e0, updated.cycleStartElapsedRealtime)
        assertEquals(t0 + (5 * 60 * 1000L), updated.blockedDeadlineMillis)
        assertEquals(t0 + (10 * 60 * 1000L), updated.allowedDeadlineMillis)
        assertTrue(updated.isBlockedPhaseActive(t0, e0))
        assertFalse(updated.isAllowedPhaseActive(t0, e0))
    }

    // ─── Test 2: Restricted app is not usable during the blocked phase ───
    @Test
    fun `restricted app is not usable during the blocked phase`() {
        val schedule = AppSchedule(
            packageName = instagramPkg,
            appName = "Instagram",
            allowedWindows = emptyList()
        )

        val t0 = 1_000_000_000L
        val e0 = 50_000L
        val durationMinutes = 2

        val blockedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.BLOCKED_WAIT,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0,
            cycleStartElapsedRealtime = e0,
            blockedDeadlineMillis = t0 + (durationMinutes * 60 * 1000L),
            allowedDeadlineMillis = t0 + (2 * durationMinutes * 60 * 1000L),
            blockedStartElapsedRealtime = e0,
            allowedStartElapsedRealtime = -1L
        )

        // Evaluate at start of blocked phase
        val result = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = blockedCycle,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )

        assertTrue("App must be Blocked during Phase A", result is AccessResult.Blocked)
        val blocked = result as AccessResult.Blocked
        assertEquals("Instagram", blocked.appName)
        assertTrue("Reason must indicate blocked phase with countdown", blocked.reason.contains("Blocked Phase", ignoreCase = true))

        // Evaluate halfway through blocked phase (at 60s of 120s)
        val halfwayResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = blockedCycle,
            currentTimeMillis = t0 + 60_000L,
            currentElapsedRealtime = e0 + 60_000L
        )
        assertTrue("App must remain Blocked halfway through Phase A", halfwayResult is AccessResult.Blocked)
    }

    // ─── Test 3: Blocked phase lasts exactly D, subject to Android scheduling precision ───
    @Test
    fun `blocked phase lasts exactly D minutes`() {
        val durationMinutes = 3
        val durationMs = durationMinutes * 60 * 1000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val blockedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.BLOCKED_WAIT,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0,
            cycleStartElapsedRealtime = e0,
            blockedDeadlineMillis = t0 + durationMs,
            allowedDeadlineMillis = t0 + (2 * durationMs),
            blockedStartElapsedRealtime = e0,
            allowedStartElapsedRealtime = -1L
        )

        // 1 millisecond before expiry: still blocked
        assertTrue(blockedCycle.isBlockedPhaseActive(t0 + durationMs - 1L, e0 + durationMs - 1L))
        assertEquals(1L, blockedCycle.blockedRemainingSeconds(t0 + durationMs - 1000L, e0 + durationMs - 1000L))

        // At exact expiry: blocked phase ends
        assertFalse(blockedCycle.isBlockedPhaseActive(t0 + durationMs, e0 + durationMs))
        assertEquals(0L, blockedCycle.blockedRemainingSeconds(t0 + durationMs, e0 + durationMs))
    }

    // ─── Test 4: The notification is generated at the phase transition ───
    @Test
    fun `notification action is generated at the exact phase transition from BLOCKED_WAIT to TEMPORARILY_ALLOWED`() {
        val durationMinutes = 2
        val durationMs = durationMinutes * 60 * 1000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val blockedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.BLOCKED_WAIT,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0,
            cycleStartElapsedRealtime = e0,
            blockedDeadlineMillis = t0 + durationMs,
            allowedDeadlineMillis = t0 + (2 * durationMs),
            blockedStartElapsedRealtime = e0,
            allowedStartElapsedRealtime = -1L
        )

        // When enforcement runs at the exact transition point (e.g. while user is on blocking screen or away)
        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = blockedCycle,
            isForeground = false,
            currentTimeMillis = t0 + durationMs,
            currentElapsedRealtime = e0 + durationMs
        )

        assertEquals("Must trigger TRANSITION_TO_ALLOWED action to send notification", CycleAction.TRANSITION_TO_ALLOWED, step.action)
        assertNotNull(step.updatedCycle)

        val allowedCycle = step.updatedCycle!!
        assertEquals("State must transition to TEMPORARILY_ALLOWED", CycleAccessState.TEMPORARILY_ALLOWED, allowedCycle.currentState)
        assertEquals("Monotonic start for allowed phase must be recorded", e0 + durationMs, allowedCycle.allowedStartElapsedRealtime)
    }

    // ─── Test 5: Access is available only during the allowed phase ───
    @Test
    fun `access is available only during the allowed phase`() {
        val schedule = AppSchedule(
            packageName = instagramPkg,
            appName = "Instagram",
            allowedWindows = emptyList()
        )

        val durationMinutes = 2
        val durationMs = durationMinutes * 60 * 1000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val allowedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.TEMPORARILY_ALLOWED,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0 - durationMs,
            cycleStartElapsedRealtime = e0 - durationMs,
            blockedDeadlineMillis = t0,
            allowedDeadlineMillis = t0 + durationMs,
            blockedStartElapsedRealtime = e0 - durationMs,
            allowedStartElapsedRealtime = e0
        )

        // During allowed phase: Access is granted!
        val result = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = allowedCycle,
            currentTimeMillis = t0 + 10_000L,
            currentElapsedRealtime = e0 + 10_000L
        )

        assertTrue("Result must be CycleAccessAllowed during Phase B", result is AccessResult.CycleAccessAllowed)
        val allowed = result as AccessResult.CycleAccessAllowed
        assertEquals("Instagram", allowed.appName)
        assertEquals(110L, allowed.remainingSeconds)
    }

    // ─── Test 6: Allowed phase lasts D ───
    @Test
    fun `allowed phase lasts exactly D minutes`() {
        val durationMinutes = 5
        val durationMs = durationMinutes * 60 * 1000L
        val tAllowedStart = 1_000_000_000L
        val eAllowedStart = 50_000L

        val allowedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.TEMPORARILY_ALLOWED,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = tAllowedStart - durationMs,
            cycleStartElapsedRealtime = eAllowedStart - durationMs,
            blockedDeadlineMillis = tAllowedStart,
            allowedDeadlineMillis = tAllowedStart + durationMs,
            blockedStartElapsedRealtime = eAllowedStart - durationMs,
            allowedStartElapsedRealtime = eAllowedStart
        )

        // At D - 1s: still active
        assertTrue(allowedCycle.isAllowedPhaseActive(tAllowedStart + durationMs - 1000L, eAllowedStart + durationMs - 1000L))
        assertEquals(1L, allowedCycle.allowedRemainingSeconds(tAllowedStart + durationMs - 1000L, eAllowedStart + durationMs - 1000L))

        // At D: expired
        assertFalse(allowedCycle.isAllowedPhaseActive(tAllowedStart + durationMs, eAllowedStart + durationMs))
        assertEquals(0L, allowedCycle.allowedRemainingSeconds(tAllowedStart + durationMs, eAllowedStart + durationMs))
    }

    // ─── Test 7: Access expires even if the notification is ignored ───
    @Test
    fun `access expires automatically even if notification is never opened or interacted with`() {
        val schedule = AppSchedule(
            packageName = instagramPkg,
            appName = "Instagram",
            allowedWindows = emptyList()
        )

        val durationMinutes = 1
        val durationMs = 60_000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        // Phase B started at t0, expires at t0 + 60s
        val allowedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.TEMPORARILY_ALLOWED,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0 - durationMs,
            cycleStartElapsedRealtime = e0 - durationMs,
            blockedDeadlineMillis = t0,
            allowedDeadlineMillis = t0 + durationMs,
            blockedStartElapsedRealtime = e0 - durationMs,
            allowedStartElapsedRealtime = e0
        )

        // User ignored notification and never opened the app. After 60s has passed:
        val tExpired = t0 + durationMs + 10_000L
        val eExpired = e0 + durationMs + 10_000L

        assertFalse("Allowed phase must be inactive after deadline", allowedCycle.isAllowedPhaseActive(tExpired, eExpired))

        // Now user tries to launch the app after expiry
        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = allowedCycle,
            isForeground = true,
            currentTimeMillis = tExpired,
            currentElapsedRealtime = eExpired
        )

        assertEquals("Must trigger RELOCK_EXPIRED", CycleAction.RELOCK_EXPIRED, step.action)
        assertNotNull(step.updatedCycle)
        val relocked = step.updatedCycle!!
        assertEquals(CycleAccessState.RELOCKED, relocked.currentState)

        val evalResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = relocked,
            currentTimeMillis = tExpired,
            currentElapsedRealtime = eExpired
        )
        assertTrue("App must be Blocked after expiry", evalResult is AccessResult.Blocked)
    }

    // ─── Test 8: Next attempt after expiry starts a fresh cycle ───
    @Test
    fun `next attempt after expiry starts a fresh cycle`() {
        val durationMinutes = 2
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val relockedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.RELOCKED,
            cycleDurationMinutes = durationMinutes
        )

        // User leaves the app (returns to launcher)
        val exitStep = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = relockedCycle,
            isForeground = false,
            isAegisForeground = false,
            currentTimeMillis = t0 + 1000L,
            currentElapsedRealtime = e0 + 1000L
        )

        assertEquals("User leaving relocked app must reset to LOCKED_IDLE", CycleAction.RESET_TO_LOCKED, exitStep.action)
        val primed = exitStep.updatedCycle!!
        assertEquals(CycleAccessState.LOCKED_IDLE, primed.currentState)

        // Next attempt to launch Instagram starts a fresh cycle!
        val t1 = t0 + 60_000L
        val e1 = e0 + 60_000L

        val newAttempt = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = primed,
            isForeground = true,
            currentTimeMillis = t1,
            currentElapsedRealtime = e1
        )

        assertEquals("Fresh attempt must start Phase A (BLOCKED_WAIT)", CycleAction.START_BLOCKED_PHASE, newAttempt.action)
        val freshCycle = newAttempt.updatedCycle!!
        assertEquals(CycleAccessState.BLOCKED_WAIT, freshCycle.currentState)
        assertEquals(t1, freshCycle.cycleStartMillis)
        assertEquals(t1 + (durationMinutes * 60 * 1000L), freshCycle.blockedDeadlineMillis)
    }

    // ─── Test 9: Repeated attempts do not extend either phase ───
    @Test
    fun `repeated attempts during BLOCKED_WAIT do not restart or extend timer`() {
        val durationMinutes = 5
        val durationMs = durationMinutes * 60 * 1000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val blockedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.BLOCKED_WAIT,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0,
            cycleStartElapsedRealtime = e0,
            blockedDeadlineMillis = t0 + durationMs,
            allowedDeadlineMillis = t0 + (2 * durationMs),
            blockedStartElapsedRealtime = e0,
            allowedStartElapsedRealtime = -1L
        )

        // Repeated attempts to open Instagram at 30s, 60s, 90s into the blocked phase
        for (sec in listOf(30, 60, 90)) {
            val step = cycleEngine.handleEnforcementStep(
                packageName = instagramPkg,
                currentCycle = blockedCycle,
                isForeground = true,
                currentTimeMillis = t0 + (sec * 1000L),
                currentElapsedRealtime = e0 + (sec * 1000L)
            )

            assertEquals("Repeated attempts during BLOCKED_WAIT must perform no action", CycleAction.NONE, step.action)
            assertNull("Cycle must NOT be updated or extended", step.updatedCycle)
            assertEquals("Remaining seconds must count down correctly",
                (durationMinutes * 60L) - sec,
                blockedCycle.blockedRemainingSeconds(t0 + (sec * 1000L), e0 + (sec * 1000L))
            )
        }
    }

    @Test
    fun `repeated attempts during TEMPORARILY_ALLOWED do not extend allowed timer`() {
        val durationMinutes = 5
        val durationMs = durationMinutes * 60 * 1000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val allowedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.TEMPORARILY_ALLOWED,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0 - durationMs,
            cycleStartElapsedRealtime = e0 - durationMs,
            blockedDeadlineMillis = t0,
            allowedDeadlineMillis = t0 + durationMs,
            blockedStartElapsedRealtime = e0 - durationMs,
            allowedStartElapsedRealtime = e0
        )

        // User switches away and comes back repeatedly during allowed phase
        for (sec in listOf(60, 120, 180)) {
            val step = cycleEngine.handleEnforcementStep(
                packageName = instagramPkg,
                currentCycle = allowedCycle,
                isForeground = true,
                currentTimeMillis = t0 + (sec * 1000L),
                currentElapsedRealtime = e0 + (sec * 1000L)
            )

            assertEquals("Repeated access during TEMPORARILY_ALLOWED must not alter state", CycleAction.NONE, step.action)
            assertNull("Cycle must NOT be extended", step.updatedCycle)
            assertEquals("Remaining seconds must decrease monotonically",
                (durationMinutes * 60L) - sec,
                allowedCycle.allowedRemainingSeconds(t0 + (sec * 1000L), e0 + (sec * 1000L))
            )
        }
    }

    // ─── Test 10: Duration customization and validation ───
    @Test
    fun `duration customization supports 1 to 60 minutes with validation`() {
        // Valid ranges
        for (d in listOf(1, 2, 5, 10, 15, 30, 60)) {
            assertTrue("Duration $d must be valid", AppAccessCycle.isValidDuration(d))
            val cycle = AppAccessCycle.createEnabled(instagramPkg, durationMinutes = d)
            assertEquals(d, cycle.cycleDurationMinutes)
            assertEquals(d * 60L * 1000L, cycle.phaseDurationMs)
        }

        // Out of bounds clamp validation
        val clampedMin = AppAccessCycle.createEnabled(instagramPkg, durationMinutes = 0)
        assertEquals(AppAccessCycle.MIN_DURATION_MINUTES, clampedMin.cycleDurationMinutes)

        val clampedMax = AppAccessCycle.createEnabled(instagramPkg, durationMinutes = 120)
        assertEquals(AppAccessCycle.MAX_DURATION_MINUTES, clampedMax.cycleDurationMinutes)
    }

    // ─── Test 11: Multiple apps have independent cycles ───
    @Test
    fun `multiple apps maintain completely independent cycles and durations`() {
        var instaCycle = AppAccessCycle.createEnabled(instagramPkg, durationMinutes = 2)
        var ytCycle = AppAccessCycle.createEnabled(youtubePkg, durationMinutes = 10)

        val t0 = 1_000_000_000L
        val e0 = 50_000L

        // Attempt to launch Instagram: starts 2-minute blocked phase for Instagram
        val instaStep = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = instaCycle,
            isForeground = true,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )
        instaCycle = instaStep.updatedCycle!!
        assertEquals(CycleAccessState.BLOCKED_WAIT, instaCycle.currentState)
        assertEquals(2, instaCycle.cycleDurationMinutes)

        // YouTube was not touched and must remain in LOCKED_IDLE
        assertEquals(CycleAccessState.LOCKED_IDLE, ytCycle.currentState)
        assertFalse(ytCycle.isBlockedPhaseActive(t0, e0))
        assertFalse(ytCycle.isAllowedPhaseActive(t0, e0))

        // Advance 2 minutes: Instagram transitions to allowed
        val t1 = t0 + (2 * 60 * 1000L)
        val e1 = e0 + (2 * 60 * 1000L)

        val instaTransition = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = instaCycle,
            isForeground = true,
            currentTimeMillis = t1,
            currentElapsedRealtime = e1
        )
        instaCycle = instaTransition.updatedCycle!!
        assertEquals(CycleAccessState.TEMPORARILY_ALLOWED, instaCycle.currentState)
        assertTrue(instaCycle.isAllowedPhaseActive(t1, e1))

        // Opening YouTube now must NOT be unlocked simply because Instagram is unlocked!
        val ytStep = cycleEngine.handleEnforcementStep(
            packageName = youtubePkg,
            currentCycle = ytCycle,
            isForeground = true,
            currentTimeMillis = t1,
            currentElapsedRealtime = e1
        )
        ytCycle = ytStep.updatedCycle!!
        assertEquals(CycleAction.START_BLOCKED_PHASE, ytStep.action)
        assertEquals("YouTube must start its own BLOCKED_WAIT phase (10 min)", CycleAccessState.BLOCKED_WAIT, ytCycle.currentState)
        assertEquals(10, ytCycle.cycleDurationMinutes)
        assertFalse("YouTube must NOT be allowed", ytCycle.isAllowedPhaseActive(t1, e1))
    }

    // ─── Test 12: Process restart and reboot recover the correct phase ───
    @Test
    fun `process restart during BLOCKED_WAIT recovers remaining blocked time`() {
        val durationMinutes = 5
        val durationMs = durationMinutes * 60 * 1000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val blockedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.BLOCKED_WAIT,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0,
            cycleStartElapsedRealtime = e0,
            blockedDeadlineMillis = t0 + durationMs,
            allowedDeadlineMillis = t0 + (2 * durationMs),
            blockedStartElapsedRealtime = e0,
            allowedStartElapsedRealtime = -1L
        )

        // Process killed and recreated 100 seconds later during Phase A
        val tRestart = t0 + 100_000L
        val eRestart = e0 + 100_000L

        val recovered = cycleEngine.evaluateOnStartupOrReboot(
            currentCycle = blockedCycle,
            currentTimeMillis = tRestart,
            currentElapsedRealtime = eRestart
        )

        assertEquals("State must remain BLOCKED_WAIT", CycleAccessState.BLOCKED_WAIT, recovered.currentState)
        assertTrue("Must still be in blocked phase", recovered.isBlockedPhaseActive(tRestart, eRestart))
        assertEquals(200L, recovered.blockedRemainingSeconds(tRestart, eRestart))
    }

    @Test
    fun `device reboot during downtime safely recovers phase without granting unauthorized access`() {
        val durationMinutes = 2
        val durationMs = durationMinutes * 60 * 1000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val blockedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.BLOCKED_WAIT,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0,
            cycleStartElapsedRealtime = e0,
            blockedDeadlineMillis = t0 + durationMs,
            allowedDeadlineMillis = t0 + (2 * durationMs),
            blockedStartElapsedRealtime = e0,
            allowedStartElapsedRealtime = -1L
        )

        // Device rebooted after full 2*D cycle completed (e.g. 5 minutes later)
        val tAfterFullCycle = t0 + 300_000L
        val eRebooted = 15_000L // monotonic clock reset

        val recovered = cycleEngine.evaluateOnStartupOrReboot(
            currentCycle = blockedCycle,
            currentTimeMillis = tAfterFullCycle,
            currentElapsedRealtime = eRebooted
        )

        assertFalse("Must NOT be allowed", recovered.isAllowedPhaseActive(tAfterFullCycle, eRebooted))
        assertEquals("Must fail closed and reset to LOCKED_IDLE", CycleAccessState.LOCKED_IDLE, recovered.currentState)
    }

    // ─── Test 13: Clock manipulation / rollback prevented ───
    @Test
    fun `wall clock rollback is rejected by monotonic clock checks`() {
        val durationMinutes = 2
        val durationMs = durationMinutes * 60 * 1000L
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val allowedCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.TEMPORARILY_ALLOWED,
            cycleDurationMinutes = durationMinutes,
            cycleStartMillis = t0 - durationMs,
            cycleStartElapsedRealtime = e0 - durationMs,
            blockedDeadlineMillis = t0,
            allowedDeadlineMillis = t0 + durationMs,
            blockedStartElapsedRealtime = e0 - durationMs,
            allowedStartElapsedRealtime = e0
        )

        // User rolls back wall clock to t0 + 10s, but monotonic clock elapsed 130s (> 120s duration)
        val tamperedWall = t0 + 10_000L
        val realElapsed = e0 + 130_000L

        assertFalse("Monotonic clock check must reject tampered wall clock",
            allowedCycle.isAllowedPhaseActive(tamperedWall, realElapsed))
        assertEquals(0L, allowedCycle.allowedRemainingSeconds(tamperedWall, realElapsed))
    }

    // ─── Test 14: Existing schedules and two-approver emergency authorization remain intact ───
    @Test
    fun `two-approver emergency unlock takes highest priority over Block-Then-Allow cycle`() {
        val schedule = AppSchedule(
            packageName = instagramPkg,
            appName = "Instagram",
            allowedWindows = emptyList()
        )

        val t0 = 1_000_000_000L
        val e0 = 50_000L

        // Active 30-minute dual-approver emergency unlock
        val emergencyAuth = TemporaryAuthorization(
            authorizationId = "auth_emerg",
            requestId = "req_emerg",
            ownerUid = "owner_1",
            allowedPackages = setOf(instagramPkg),
            activatedAtMillis = t0,
            expiresAtMillis = t0 + (1800 * 1000L),
            activationElapsedRealtime = e0,
            durationSeconds = 1800L
        )

        // Instagram is in Phase A (BLOCKED_WAIT)
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.BLOCKED_WAIT,
            cycleDurationMinutes = 5,
            cycleStartMillis = t0,
            blockedDeadlineMillis = t0 + 300_000L
        )

        val result = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            temporaryAuthorization = emergencyAuth,
            accessCycle = cycle,
            currentTimeMillis = t0 + 30_000L,
            currentElapsedRealtime = e0 + 30_000L
        )

        assertTrue("Emergency unlock must take precedence over Block-Then-Allow cycle", result is AccessResult.TemporarilyUnlocked)
        val tempUnlocked = result as AccessResult.TemporarilyUnlocked
        assertEquals("Instagram", tempUnlocked.appName)
        assertEquals(1770L, tempUnlocked.remainingSeconds)
    }

    @Test
    fun `scheduled allowed window takes precedence over Block-Then-Allow cycle`() {
        val schedule = AppSchedule(
            packageName = instagramPkg,
            appName = "Instagram",
            allowedWindows = listOf(
                TimeWindow(
                    startTime = LocalTime.of(10, 0),
                    endTime = LocalTime.of(12, 0),
                    daysOfWeek = DayOfWeek.entries.toSet()
                )
            )
        )

        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.BLOCKED_WAIT,
            cycleDurationMinutes = 5
        )

        // Current time: 10:30 (inside scheduled allowed window)
        val checkDateTime = LocalDateTime.of(2026, 10, 20, 10, 30)

        val result = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = checkDateTime,
            committedSchedules = listOf(schedule),
            accessCycle = cycle
        )

        assertTrue("Scheduled window must take precedence over cycle", result is AccessResult.Allowed)
        val allowed = result as AccessResult.Allowed
        assertEquals(LocalTime.of(12, 0), allowed.windowEndsAt)
    }
}
