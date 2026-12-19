package com.aegis.app.domain.engine

import com.aegis.app.domain.model.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Automated tests for Aegis On-Demand Access with Mandatory Cooldown.
 *
 * Verifies all specification requirements:
 * 1. Access begins immediately on an eligible attempt (READY_TO_USE -> IN_USE_WINDOW).
 * 2. X starts only when access is granted, not when opening Aegis or viewing settings.
 * 3. Repeated launch attempts during IN_USE_WINDOW do not extend or reset X.
 * 4. X expiry actively blocks the app and starts Y cooldown.
 * 5. Attempts during Y do not grant access or reset the cooldown (critical 5m cooldown, retry at 2m -> 3m remaining).
 * 6. The app remains blocked after Y expires until a new attempt occurs (COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT).
 * 7. A new attempt after Y grants a fresh X window.
 * 8. Acceptance timeline cycle repeats indefinitely (10:00 -> 10:02 -> 10:04 -> 10:07 -> 10:09 -> 10:11 -> 10:16).
 * 9. Different apps have independent timers and X/Y durations (Instagram vs YouTube).
 * 10. Restart and reboot do not grant additional access and fail closed.
 * 11. Existing commitments, schedules, and two-approver emergency authorizations remain intact with proper precedence.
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

    // ─── Requirement 1: Access begins immediately on an eligible attempt ───
    @Test
    fun `access begins immediately on an eligible attempt`() {
        val cycle = AppAccessCycle.createEnabled(
            packageName = instagramPkg,
            allowedMinutes = 2,
            blockedMinutes = 5
        )
        assertEquals(CycleAccessState.READY_TO_USE, cycle.currentState)

        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = true,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )

        assertEquals("First attempt must trigger START_ALLOWED_WINDOW", CycleAction.START_ALLOWED_WINDOW, step.action)
        assertNotNull(step.updatedCycle)

        val updated = step.updatedCycle!!
        assertEquals("State must be IN_USE_WINDOW", CycleAccessState.IN_USE_WINDOW, updated.currentState)
        assertEquals(t0, updated.allowedStartMillis)
        assertEquals(e0, updated.allowedStartElapsedRealtime)
        assertEquals(t0 + (2 * 60 * 1000L), updated.allowedDeadlineMillis)
        assertTrue(updated.isAllowedPhaseActive(t0, e0))
        assertFalse(updated.isCooldownActive(t0, e0))

        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())
        val evalResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = updated,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )
        assertTrue("App must be allowed immediately without initial blocking", evalResult is AccessResult.CycleAccessAllowed)
        val cycleAllowed = evalResult as AccessResult.CycleAccessAllowed
        assertEquals(120L, cycleAllowed.remainingSeconds)
    }

    // ─── Requirement 2: X starts only when access is granted, not when viewing settings ───
    @Test
    fun `X starts only when access is granted, not when viewing Aegis`() {
        val cycle = AppAccessCycle.createEnabled(
            packageName = instagramPkg,
            allowedMinutes = 2,
            blockedMinutes = 5
        )
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        // User opens Aegis and views settings screen at t0. Target app is in background.
        val bgStep = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = false,
            isAegisForeground = true,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )
        assertEquals("No action taken when app is in background", CycleAction.NONE, bgStep.action)
        assertNull("Cycle state must not change when merely viewing Aegis", bgStep.updatedCycle)

        // 10 minutes later, user actually opens Instagram
        val t1 = t0 + 600_000L
        val e1 = e0 + 600_000L
        val fgStep = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = true,
            currentTimeMillis = t1,
            currentElapsedRealtime = e1
        )
        assertEquals(CycleAction.START_ALLOWED_WINDOW, fgStep.action)
        val updated = fgStep.updatedCycle!!
        assertEquals("Timer X must start at t1 when access is granted", t1, updated.allowedStartMillis)
        assertEquals(t1 + 120_000L, updated.allowedDeadlineMillis)
    }

    // ─── Requirement 3: Repeated launch attempts during IN_USE_WINDOW do not extend or reset X ───
    @Test
    fun `repeated launch attempts during IN_USE_WINDOW do not extend or reset X`() {
        val t0 = 1_000_000_000L
        val e0 = 50_000L
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.IN_USE_WINDOW,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5,
            allowedStartMillis = t0,
            allowedDeadlineMillis = t0 + 120_000L,
            allowedStartElapsedRealtime = e0
        )

        // User switches back to Instagram at t0 + 60s
        val t1 = t0 + 60_000L
        val e1 = e0 + 60_000L
        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = true,
            currentTimeMillis = t1,
            currentElapsedRealtime = e1
        )
        assertEquals("Repeated attempt must take no action", CycleAction.NONE, step.action)
        assertNull("Cycle must not be modified or timer reset", step.updatedCycle)

        // Verify remaining time decreases rather than resetting
        val remaining = cycle.allowedRemainingSeconds(t1, e1)
        assertEquals("Remaining time must be 60 seconds", 60L, remaining)
    }

    // ─── Requirement 4: X expiry actively blocks the app and starts Y cooldown ───
    @Test
    fun `X expiry actively blocks the app and starts Y cooldown`() {
        val t0 = 1_000_000_000L
        val e0 = 50_000L
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.IN_USE_WINDOW,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5,
            allowedStartMillis = t0,
            allowedDeadlineMillis = t0 + 120_000L,
            allowedStartElapsedRealtime = e0
        )

        // At t0 + 120s, X expires while app is in foreground
        val tExpire = t0 + 120_000L
        val eExpire = e0 + 120_000L

        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = true,
            currentTimeMillis = tExpire,
            currentElapsedRealtime = eExpire
        )

        assertEquals("Expiry must trigger START_COOLDOWN", CycleAction.START_COOLDOWN, step.action)
        assertNotNull(step.updatedCycle)
        val cooldownCycle = step.updatedCycle!!
        assertEquals(CycleAccessState.COOLDOWN, cooldownCycle.currentState)
        assertEquals(tExpire, cooldownCycle.cooldownStartMillis)
        assertEquals(tExpire + 300_000L, cooldownCycle.cooldownDeadlineMillis)
        assertEquals(eExpire, cooldownCycle.cooldownStartElapsedRealtime)

        // Evaluator must actively block the app
        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())
        val evalResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = cooldownCycle,
            currentTimeMillis = tExpire,
            currentElapsedRealtime = eExpire
        )
        assertTrue("App must be actively blocked upon X expiry", evalResult is AccessResult.Blocked)
        val blocked = evalResult as AccessResult.Blocked
        assertTrue("Reason should indicate cooldown", blocked.reason.contains("Cooldown", ignoreCase = true))
    }

    // ─── Requirement 5: Attempts during Y do not grant access or reset cooldown ───
    @Test
    fun `attempts during Y do not grant access or reset cooldown`() {
        val tCooldownStart = 1_000_000_000L
        val eCooldownStart = 50_000L
        val yDurationMs = 5 * 60 * 1000L // 5 minutes

        val cooldownCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.COOLDOWN,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5,
            cooldownStartMillis = tCooldownStart,
            cooldownDeadlineMillis = tCooldownStart + yDurationMs,
            cooldownStartElapsedRealtime = eCooldownStart
        )

        // User retries after 2 minutes (120 seconds in)
        val tRetry = tCooldownStart + 120_000L
        val eRetry = eCooldownStart + 120_000L

        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cooldownCycle,
            isForeground = true,
            currentTimeMillis = tRetry,
            currentElapsedRealtime = eRetry
        )

        assertEquals("No state transition on retry during cooldown", CycleAction.NONE, step.action)
        val updated = step.updatedCycle ?: cooldownCycle
        assertEquals("Cooldown deadline must not be altered", tCooldownStart + yDurationMs, updated.cooldownDeadlineMillis)

        // Critical requirement verification: 5m cooldown, retry after 2m -> remaining must be exactly 3 minutes (180s)
        val remainingSec = updated.cooldownRemainingSeconds(tRetry, eRetry)
        assertEquals("Remaining cooldown must be 180 seconds (3 minutes)", 180L, remainingSec)

        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())
        val evalResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = updated,
            currentTimeMillis = tRetry,
            currentElapsedRealtime = eRetry
        )
        assertTrue("App must remain blocked on retry", evalResult is AccessResult.Blocked)
    }

    // ─── Requirement 6: App remains blocked after Y expires until new attempt ───
    @Test
    fun `app remains blocked after Y expires until a new attempt occurs`() {
        val tCooldownStart = 1_000_000_000L
        val eCooldownStart = 50_000L
        val yDurationMs = 5 * 60 * 1000L

        val cooldownCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.COOLDOWN,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5,
            cooldownStartMillis = tCooldownStart,
            cooldownDeadlineMillis = tCooldownStart + yDurationMs,
            cooldownStartElapsedRealtime = eCooldownStart
        )

        // At tCooldownStart + 300s, Y elapses while app is in background (user is on home screen)
        val tCooldownEnd = tCooldownStart + yDurationMs
        val eCooldownEnd = eCooldownStart + yDurationMs

        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cooldownCycle,
            isForeground = false,
            currentTimeMillis = tCooldownEnd,
            currentElapsedRealtime = eCooldownEnd
        )

        assertEquals("Must transition to COOLDOWN_EXPIRED_WAITING in background", CycleAction.COOLDOWN_EXPIRED_WAITING, step.action)
        assertNotNull(step.updatedCycle)
        val waitingCycle = step.updatedCycle!!
        assertEquals(CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT, waitingCycle.currentState)
        assertFalse("App must NOT be in allowed phase automatically", waitingCycle.isAllowedPhaseActive(tCooldownEnd, eCooldownEnd))

        // Check 2 minutes later without user attempt: still waiting, X has NOT started
        val tLater = tCooldownEnd + 120_000L
        val eLater = eCooldownEnd + 120_000L
        val bgLater = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = waitingCycle,
            isForeground = false,
            currentTimeMillis = tLater,
            currentElapsedRealtime = eLater
        )
        assertEquals(CycleAction.NONE, bgLater.action)
        assertFalse(waitingCycle.isAllowedPhaseActive(tLater, eLater))

        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())
        val evalResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = waitingCycle,
            currentTimeMillis = tLater,
            currentElapsedRealtime = eLater
        )
        assertTrue("App remains inaccessible until new genuine attempt", evalResult is AccessResult.Blocked)
    }

    // ─── Requirement 7: A new attempt after Y grants a fresh X window ───
    @Test
    fun `new attempt after Y grants fresh X window`() {
        val waitingCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5
        )

        val tAttempt = 1_000_600_000L
        val eAttempt = 650_000L

        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = waitingCycle,
            isForeground = true,
            currentTimeMillis = tAttempt,
            currentElapsedRealtime = eAttempt
        )

        assertEquals("New attempt must start allowed window", CycleAction.START_ALLOWED_WINDOW, step.action)
        assertNotNull(step.updatedCycle)
        val freshCycle = step.updatedCycle!!
        assertEquals(CycleAccessState.IN_USE_WINDOW, freshCycle.currentState)
        assertEquals(tAttempt, freshCycle.allowedStartMillis)
        assertEquals(tAttempt + 120_000L, freshCycle.allowedDeadlineMillis)
        assertEquals(eAttempt, freshCycle.allowedStartElapsedRealtime)
        assertTrue(freshCycle.isAllowedPhaseActive(tAttempt, eAttempt))
    }

    // ─── Requirement 8: Example acceptance timeline repeated indefinitely ───
    @Test
    fun `full acceptance timeline operates correctly through multiple cycles`() {
        var cycle = AppAccessCycle.createEnabled(
            packageName = instagramPkg,
            allowedMinutes = 2,
            blockedMinutes = 5
        )
        assertEquals(CycleAccessState.READY_TO_USE, cycle.currentState)

        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())

        // 10:00 — User attempts to open Instagram. It opens; X begins.
        val t1000 = 10_000_000L
        val e1000 = 10_000L
        val step1 = cycleEngine.handleEnforcementStep(instagramPkg, cycle, isForeground = true, currentTimeMillis = t1000, currentElapsedRealtime = e1000)
        cycle = step1.updatedCycle!!
        assertEquals(CycleAccessState.IN_USE_WINDOW, cycle.currentState)
        assertTrue(evaluator.isAppAllowed(instagramPkg, LocalDateTime.now(), listOf(schedule), accessCycle = cycle, currentTimeMillis = t1000, currentElapsedRealtime = e1000) is AccessResult.CycleAccessAllowed)

        // 10:02 — X expires. Instagram is blocked; Y begins.
        val t1002 = t1000 + (2 * 60 * 1000L)
        val e1002 = e1000 + (2 * 60 * 1000L)
        val step2 = cycleEngine.handleEnforcementStep(instagramPkg, cycle, isForeground = true, currentTimeMillis = t1002, currentElapsedRealtime = e1002)
        cycle = step2.updatedCycle!!
        assertEquals(CycleAccessState.COOLDOWN, cycle.currentState)
        assertEquals(t1002 + (5 * 60 * 1000L), cycle.cooldownDeadlineMillis)
        assertTrue(evaluator.isAppAllowed(instagramPkg, LocalDateTime.now(), listOf(schedule), accessCycle = cycle, currentTimeMillis = t1002, currentElapsedRealtime = e1002) is AccessResult.Blocked)

        // 10:04 — User retries. Instagram remains blocked because Y has not elapsed.
        val t1004 = t1000 + (4 * 60 * 1000L)
        val e1004 = e1000 + (4 * 60 * 1000L)
        val step3 = cycleEngine.handleEnforcementStep(instagramPkg, cycle, isForeground = true, currentTimeMillis = t1004, currentElapsedRealtime = e1004)
        if (step3.updatedCycle != null) cycle = step3.updatedCycle!!
        assertEquals(CycleAccessState.COOLDOWN, cycle.currentState)
        assertEquals("Cooldown deadline remains 10:07", t1002 + (5 * 60 * 1000L), cycle.cooldownDeadlineMillis)
        assertEquals("Remaining time is 3 minutes (180s)", 180L, cycle.cooldownRemainingSeconds(t1004, e1004))
        assertTrue(evaluator.isAppAllowed(instagramPkg, LocalDateTime.now(), listOf(schedule), accessCycle = cycle, currentTimeMillis = t1004, currentElapsedRealtime = e1004) is AccessResult.Blocked)

        // 10:07 — Y expires. Instagram remains inaccessible and waits for a new attempt.
        val t1007 = t1000 + (7 * 60 * 1000L)
        val e1007 = e1000 + (7 * 60 * 1000L)
        val step4 = cycleEngine.handleEnforcementStep(instagramPkg, cycle, isForeground = false, currentTimeMillis = t1007, currentElapsedRealtime = e1007)
        cycle = step4.updatedCycle!!
        assertEquals(CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT, cycle.currentState)
        assertFalse("Instagram is not automatically unlocked", cycle.isAllowedPhaseActive(t1007, e1007))
        assertTrue(evaluator.isAppAllowed(instagramPkg, LocalDateTime.now(), listOf(schedule), accessCycle = cycle, currentTimeMillis = t1007, currentElapsedRealtime = e1007) is AccessResult.Blocked)

        // 10:09 — User attempts again. Instagram opens; a fresh X window begins.
        val t1009 = t1000 + (9 * 60 * 1000L)
        val e1009 = e1000 + (9 * 60 * 1000L)
        val step5 = cycleEngine.handleEnforcementStep(instagramPkg, cycle, isForeground = true, currentTimeMillis = t1009, currentElapsedRealtime = e1009)
        cycle = step5.updatedCycle!!
        assertEquals(CycleAccessState.IN_USE_WINDOW, cycle.currentState)
        assertEquals("Fresh X window begins at 10:09 and ends at 10:11", t1009 + (2 * 60 * 1000L), cycle.allowedDeadlineMillis)
        assertTrue(evaluator.isAppAllowed(instagramPkg, LocalDateTime.now(), listOf(schedule), accessCycle = cycle, currentTimeMillis = t1009, currentElapsedRealtime = e1009) is AccessResult.CycleAccessAllowed)

        // 10:11 — Instagram is blocked again, and a fresh Y cooldown begins.
        val t1011 = t1000 + (11 * 60 * 1000L)
        val e1011 = e1000 + (11 * 60 * 1000L)
        val step6 = cycleEngine.handleEnforcementStep(instagramPkg, cycle, isForeground = true, currentTimeMillis = t1011, currentElapsedRealtime = e1011)
        cycle = step6.updatedCycle!!
        assertEquals(CycleAccessState.COOLDOWN, cycle.currentState)
        assertEquals("Fresh Y cooldown ends at 10:16", t1011 + (5 * 60 * 1000L), cycle.cooldownDeadlineMillis)
        assertTrue(evaluator.isAppAllowed(instagramPkg, LocalDateTime.now(), listOf(schedule), accessCycle = cycle, currentTimeMillis = t1011, currentElapsedRealtime = e1011) is AccessResult.Blocked)

        // 10:16 — Cooldown expires. Instagram waits for another user attempt.
        val t1016 = t1000 + (16 * 60 * 1000L)
        val e1016 = e1000 + (16 * 60 * 1000L)
        val step7 = cycleEngine.handleEnforcementStep(instagramPkg, cycle, isForeground = false, currentTimeMillis = t1016, currentElapsedRealtime = e1016)
        cycle = step7.updatedCycle!!
        assertEquals(CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT, cycle.currentState)
    }

    // ─── Requirement 9: Independent per-app state and durations ───
    @Test
    fun `different apps have independent timers and durations`() {
        val instaCycle = AppAccessCycle.createEnabled(
            packageName = instagramPkg,
            allowedMinutes = 2,
            blockedMinutes = 5
        )
        val ytCycle = AppAccessCycle.createEnabled(
            packageName = youtubePkg,
            allowedMinutes = 10,
            blockedMinutes = 30
        )

        val t0 = 1_000_000_000L
        val e0 = 50_000L

        // Open Instagram at t0
        val instaStep = cycleEngine.handleEnforcementStep(instagramPkg, instaCycle, isForeground = true, currentTimeMillis = t0, currentElapsedRealtime = e0)
        val updatedInsta = instaStep.updatedCycle!!
        assertEquals(CycleAccessState.IN_USE_WINDOW, updatedInsta.currentState)
        assertEquals(t0 + 120_000L, updatedInsta.allowedDeadlineMillis)

        // YouTube must remain untouched in READY_TO_USE
        assertEquals(CycleAccessState.READY_TO_USE, ytCycle.currentState)
        assertEquals(10, ytCycle.allowedDurationMinutes)
        assertEquals(30, ytCycle.blockedDurationMinutes)
        assertEquals(0L, ytCycle.allowedDeadlineMillis)

        // Later Instagram enters cooldown
        val t1 = t0 + 120_000L
        val e1 = e0 + 120_000L
        val instaCooldownStep = cycleEngine.handleEnforcementStep(instagramPkg, updatedInsta, isForeground = true, currentTimeMillis = t1, currentElapsedRealtime = e1)
        val instaInCooldown = instaCooldownStep.updatedCycle!!
        assertEquals(CycleAccessState.COOLDOWN, instaInCooldown.currentState)

        // Now open YouTube: it opens immediately with its own 10-minute window
        val ytStep = cycleEngine.handleEnforcementStep(youtubePkg, ytCycle, isForeground = true, currentTimeMillis = t1, currentElapsedRealtime = e1)
        val updatedYt = ytStep.updatedCycle!!
        assertEquals(CycleAccessState.IN_USE_WINDOW, updatedYt.currentState)
        assertEquals(t1 + (10 * 60 * 1000L), updatedYt.allowedDeadlineMillis)

        // Instagram remains in its 5-minute cooldown
        assertEquals(CycleAccessState.COOLDOWN, instaInCooldown.currentState)
        assertEquals(t1 + (5 * 60 * 1000L), instaInCooldown.cooldownDeadlineMillis)
    }

    // ─── Requirement 10: Restart and reboot recovery fails closed ───
    @Test
    fun `reboot during cooldown preserves remaining time and does not grant access`() {
        val tStart = 1_000_000_000L
        val eStart = 50_000L
        val yMs = 300_000L // 5 minutes

        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.COOLDOWN,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5,
            cooldownStartMillis = tStart,
            cooldownDeadlineMillis = tStart + yMs,
            cooldownStartElapsedRealtime = eStart
        )

        // Device reboots after 2 minutes of downtime (elapsedRealtime resets to small value)
        val tReboot = tStart + 120_000L
        val eReboot = 5_000L // Reset after boot

        val recovered = cycleEngine.evaluateOnStartupOrReboot(cycle, currentTimeMillis = tReboot, currentElapsedRealtime = eReboot)
        assertEquals(CycleAccessState.COOLDOWN, recovered.currentState)
        assertEquals(tStart + yMs, recovered.cooldownDeadlineMillis)

        // 3 minutes remaining
        assertEquals(180L, recovered.cooldownRemainingSeconds(tReboot, eReboot))
        assertTrue(recovered.isCooldownActive(tReboot, eReboot))
    }

    @Test
    fun `reboot after window expiry transitions to waiting without granting access`() {
        val tStart = 1_000_000_000L
        val eStart = 50_000L
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.IN_USE_WINDOW,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5,
            allowedStartMillis = tStart,
            allowedDeadlineMillis = tStart + 120_000L,
            allowedStartElapsedRealtime = eStart
        )

        // Device reboots 15 minutes later (both allowed window and cooldown expired while off)
        val tReboot = tStart + 900_000L
        val eReboot = 10_000L

        val recovered = cycleEngine.evaluateOnStartupOrReboot(cycle, currentTimeMillis = tReboot, currentElapsedRealtime = eReboot)
        assertEquals("Must fail closed to COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT", CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT, recovered.currentState)
        assertFalse("Must NOT be in allowed window", recovered.isAllowedPhaseActive(tReboot, eReboot))
    }

    // ─── Requirement 11: Commitments and two-approver authorizations remain intact ───
    @Test
    fun `two-approver emergency authorization overrides active cooldown`() {
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        val emergencyAuth = com.aegis.app.domain.model.TemporaryAuthorization(
            authorizationId = "auth_123",
            requestId = "req_123",
            ownerUid = "owner_123",
            allowedPackages = setOf(instagramPkg),
            activatedAtMillis = t0,
            expiresAtMillis = t0 + 1_800_000L, // 30 minutes
            activationElapsedRealtime = e0,
            durationSeconds = 1800L
        )

        val cooldownCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            currentState = CycleAccessState.COOLDOWN,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5,
            cooldownStartMillis = t0,
            cooldownDeadlineMillis = t0 + 300_000L
        )

        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())

        val result = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            temporaryAuthorization = emergencyAuth,
            accessCycle = cooldownCycle,
            currentTimeMillis = t0 + 30_000L,
            currentElapsedRealtime = e0 + 30_000L
        )

        assertTrue("Emergency unlock must take precedence over on-demand cooldown", result is AccessResult.TemporarilyUnlocked)
        val tempUnlocked = result as AccessResult.TemporarilyUnlocked
        assertEquals(1770L, tempUnlocked.remainingSeconds)
    }

    @Test
    fun `scheduled allowed window takes precedence over on-demand cycle`() {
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
            currentState = CycleAccessState.COOLDOWN,
            allowedDurationMinutes = 2,
            blockedDurationMinutes = 5
        )

        // Time is 10:30 (inside scheduled allowed window)
        val checkDateTime = LocalDateTime.of(2026, 10, 20, 10, 30)

        val result = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = checkDateTime,
            committedSchedules = listOf(schedule),
            accessCycle = cycle
        )

        assertTrue("Scheduled window must take precedence over on-demand cycle", result is AccessResult.Allowed)
        val allowed = result as AccessResult.Allowed
        assertEquals(LocalTime.of(12, 0), allowed.windowEndsAt)
    }

    // ─── Requirement 12: Mode A (Block First, Then Allow) Cycle ───
    @Test
    fun `mode A initial attempt blocks for X minutes before allowing access`() {
        val cycle = AppAccessCycle.createEnabled(
            packageName = instagramPkg,
            mode = RestrictionMode.MODE_A_BLOCK_FIRST,
            modeABlockMinutes = 5,
            modeAAllowMinutes = 5
        )
        assertEquals(RestrictionMode.MODE_A_BLOCK_FIRST, cycle.restrictionMode)
        assertEquals(CycleAccessState.READY_TO_USE, cycle.currentState)

        val t0 = 1_000_000_000L
        val e0 = 50_000L

        // Attempt 1: User tries to open Instagram in Mode A
        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = true,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )

        assertEquals("Mode A first attempt must trigger START_BLOCKED_WAIT", CycleAction.START_BLOCKED_WAIT, step.action)
        assertNotNull(step.updatedCycle)

        val waitCycle = step.updatedCycle!!
        assertEquals(CycleAccessState.BLOCKED_WAIT, waitCycle.currentState)
        assertEquals(t0, waitCycle.cooldownStartMillis)
        assertEquals(t0 + (5 * 60 * 1000L), waitCycle.cooldownDeadlineMillis)
        assertEquals(e0, waitCycle.cooldownStartElapsedRealtime)
        assertTrue(waitCycle.isCooldownActive(t0, e0))
        assertFalse(waitCycle.isAllowedPhaseActive(t0, e0))

        // Evaluator must block with Mode A specific reason
        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())
        val evalResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = waitCycle,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )
        assertTrue("Mode A must block initially", evalResult is AccessResult.Blocked)
        val blocked = evalResult as AccessResult.Blocked
        assertTrue("Blocked reason must indicate wait period", blocked.reason.contains("Wait period active"))
    }

    @Test
    fun `mode A repeated attempts during block phase do not reset or shorten X`() {
        val t0 = 1_000_000_000L
        val e0 = 50_000L
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            restrictionMode = RestrictionMode.MODE_A_BLOCK_FIRST,
            currentState = CycleAccessState.BLOCKED_WAIT,
            modeABlockMinutes = 5,
            modeAAllowMinutes = 5,
            cooldownStartMillis = t0,
            cooldownDeadlineMillis = t0 + 300_000L,
            cooldownStartElapsedRealtime = e0
        )

        // Attempt 2 minutes in (3 minutes remaining)
        val t1 = t0 + 120_000L
        val e1 = e0 + 120_000L
        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = true,
            currentTimeMillis = t1,
            currentElapsedRealtime = e1
        )

        assertEquals("No action on repeated attempt during wait", CycleAction.NONE, step.action)
        assertNull("Timer must not be reset", step.updatedCycle)
        assertEquals(180L, cycle.cooldownRemainingSeconds(t1, e1))
    }

    @Test
    fun `mode A automatically transitions to allowed phase after X expires`() {
        val t0 = 1_000_000_000L
        val e0 = 50_000L
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            restrictionMode = RestrictionMode.MODE_A_BLOCK_FIRST,
            currentState = CycleAccessState.BLOCKED_WAIT,
            modeABlockMinutes = 5,
            modeAAllowMinutes = 5,
            cooldownStartMillis = t0,
            cooldownDeadlineMillis = t0 + 300_000L,
            cooldownStartElapsedRealtime = e0
        )

        // Wait period expires at t0 + 300s
        val tExpire = t0 + 300_000L
        val eExpire = e0 + 300_000L

        // Background enforcement check triggers auto-transition
        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = false,
            currentTimeMillis = tExpire,
            currentElapsedRealtime = eExpire
        )

        assertEquals("Expiry of wait must trigger TRANSITION_TO_ALLOWED", CycleAction.TRANSITION_TO_ALLOWED, step.action)
        assertNotNull(step.updatedCycle)
        val allowedCycle = step.updatedCycle!!
        assertEquals(CycleAccessState.IN_USE_WINDOW, allowedCycle.currentState)
        assertEquals(tExpire, allowedCycle.allowedStartMillis)
        assertEquals(tExpire + 300_000L, allowedCycle.allowedDeadlineMillis)
        assertTrue(allowedCycle.isAllowedPhaseActive(tExpire, eExpire))

        // Evaluator must now allow access for Y minutes
        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())
        val evalResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = allowedCycle,
            currentTimeMillis = tExpire + 30_000L,
            currentElapsedRealtime = eExpire + 30_000L
        )
        assertTrue("App must be allowed after wait period expires", evalResult is AccessResult.CycleAccessAllowed)
        val cycleAllowed = evalResult as AccessResult.CycleAccessAllowed
        assertEquals(270L, cycleAllowed.remainingSeconds)
    }

    @Test
    fun `mode A blocks again when allowed window Y expires and resets to ready`() {
        val t0 = 1_000_000_000L
        val e0 = 50_000L
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            restrictionMode = RestrictionMode.MODE_A_BLOCK_FIRST,
            currentState = CycleAccessState.IN_USE_WINDOW,
            modeABlockMinutes = 5,
            modeAAllowMinutes = 5,
            allowedStartMillis = t0,
            allowedDeadlineMillis = t0 + 300_000L,
            allowedStartElapsedRealtime = e0
        )

        // Allowed window expires at t0 + 300s
        val tExpire = t0 + 300_000L
        val eExpire = e0 + 300_000L

        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = cycle,
            isForeground = true,
            currentTimeMillis = tExpire,
            currentElapsedRealtime = eExpire
        )

        assertEquals("Expiry of allowed window must trigger END_ALLOWED_WINDOW", CycleAction.END_ALLOWED_WINDOW, step.action)
        assertNotNull(step.updatedCycle)
        val resetCycle = step.updatedCycle!!
        assertEquals(CycleAccessState.READY_TO_USE, resetCycle.currentState)
        assertFalse(resetCycle.isAllowedPhaseActive(tExpire, eExpire))

        // Evaluator blocks access immediately
        val schedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())
        val evalResult = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            accessCycle = resetCycle,
            currentTimeMillis = tExpire,
            currentElapsedRealtime = eExpire
        )
        assertTrue("App must be blocked when Y expires", evalResult is AccessResult.Blocked)

        // Next attempt starts a new Mode A wait period
        val nextStep = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = resetCycle,
            isForeground = true,
            currentTimeMillis = tExpire + 10_000L,
            currentElapsedRealtime = eExpire + 10_000L
        )
        assertEquals(CycleAction.START_BLOCKED_WAIT, nextStep.action)
        assertEquals(CycleAccessState.BLOCKED_WAIT, nextStep.updatedCycle?.currentState)
    }

    // ─── Requirement 13: Mode Switching Safety ───
    @Test
    fun `switching mode during active allowed window revokes allowed state to prevent accidental access`() {
        val t0 = 1_000_000_000L
        val e0 = 50_000L
        val modeBCycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            restrictionMode = RestrictionMode.MODE_B_USE_FIRST,
            currentState = CycleAccessState.IN_USE_WINDOW,
            modeBAllowMinutes = 2,
            modeBBlockMinutes = 5,
            allowedStartMillis = t0,
            allowedDeadlineMillis = t0 + 120_000L,
            allowedStartElapsedRealtime = e0
        )
        assertTrue(modeBCycle.isAllowedPhaseActive(t0, e0))

        // Simulate safe repository switch logic
        val switchedToModeA = modeBCycle.copy(
            restrictionMode = RestrictionMode.MODE_A_BLOCK_FIRST,
            currentState = CycleAccessState.READY_TO_USE,
            allowedStartMillis = 0L,
            allowedDeadlineMillis = 0L,
            allowedStartElapsedRealtime = 0L
        )
        assertFalse("Switched cycle must revoke allowed window", switchedToModeA.isAllowedPhaseActive(t0, e0))
        assertEquals(CycleAccessState.READY_TO_USE, switchedToModeA.currentState)

        // Attempting to open now initiates Mode A wait period, never accidental access
        val step = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = switchedToModeA,
            isForeground = true,
            currentTimeMillis = t0 + 10_000L,
            currentElapsedRealtime = e0 + 10_000L
        )
        assertEquals(CycleAction.START_BLOCKED_WAIT, step.action)
        assertEquals(CycleAccessState.BLOCKED_WAIT, step.updatedCycle?.currentState)
    }

    // ─── Requirement 14: Independent Per-App Settings and Timing ───
    @Test
    fun `independent per-app modes and timing execute concurrently without interference`() {
        val t0 = 1_000_000_000L
        val e0 = 50_000L

        // Instagram is Mode A: Block 5m, Allow 5m
        var instaCycle = AppAccessCycle.createEnabled(
            packageName = instagramPkg,
            mode = RestrictionMode.MODE_A_BLOCK_FIRST,
            modeABlockMinutes = 5,
            modeAAllowMinutes = 5
        )

        // YouTube is Mode B: Allow 2m, Block 5m
        var ytCycle = AppAccessCycle.createEnabled(
            packageName = youtubePkg,
            mode = RestrictionMode.MODE_B_USE_FIRST,
            modeBAllowMinutes = 2,
            modeBBlockMinutes = 5
        )

        // User opens Instagram -> Mode A triggers START_BLOCKED_WAIT
        val instaStep = cycleEngine.handleEnforcementStep(
            packageName = instagramPkg,
            currentCycle = instaCycle,
            isForeground = true,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )
        assertEquals(CycleAction.START_BLOCKED_WAIT, instaStep.action)
        instaCycle = instaStep.updatedCycle!!

        // User opens YouTube -> Mode B triggers START_ALLOWED_WINDOW immediately
        val ytStep = cycleEngine.handleEnforcementStep(
            packageName = youtubePkg,
            currentCycle = ytCycle,
            isForeground = true,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )
        assertEquals(CycleAction.START_ALLOWED_WINDOW, ytStep.action)
        ytCycle = ytStep.updatedCycle!!

        // Verify independent states
        assertEquals(CycleAccessState.BLOCKED_WAIT, instaCycle.currentState)
        assertEquals(CycleAccessState.IN_USE_WINDOW, ytCycle.currentState)

        val instaSchedule = AppSchedule(packageName = instagramPkg, appName = "Instagram", allowedWindows = emptyList())
        val ytSchedule = AppSchedule(packageName = youtubePkg, appName = "YouTube", allowedWindows = emptyList())

        val instaEval = evaluator.isAppAllowed(
            packageName = instagramPkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(instaSchedule),
            accessCycle = instaCycle,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )
        val ytEval = evaluator.isAppAllowed(
            packageName = youtubePkg,
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(ytSchedule),
            accessCycle = ytCycle,
            currentTimeMillis = t0,
            currentElapsedRealtime = e0
        )

        assertTrue("Instagram must be blocked", instaEval is AccessResult.Blocked)
        assertTrue("YouTube must be allowed", ytEval is AccessResult.CycleAccessAllowed)
    }

    // ─── Requirement 15: Reboot Recovery in Mode A ───
    @Test
    fun `reboot recovery in mode A preserves active wait period and fails closed`() {
        val tStart = 1_000_000_000L
        val eStart = 50_000L
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            restrictionMode = RestrictionMode.MODE_A_BLOCK_FIRST,
            currentState = CycleAccessState.BLOCKED_WAIT,
            modeABlockMinutes = 5,
            modeAAllowMinutes = 5,
            cooldownStartMillis = tStart,
            cooldownDeadlineMillis = tStart + 300_000L,
            cooldownStartElapsedRealtime = eStart
        )

        // Device reboots after 2 minutes of waiting (3 minutes left)
        val tReboot = tStart + 120_000L
        val eReboot = 10_000L // Elapsed realtime resets

        val recovered = cycleEngine.evaluateOnStartupOrReboot(
            cycle,
            currentTimeMillis = tReboot,
            currentElapsedRealtime = eReboot
        )

        assertEquals("Must remain in BLOCKED_WAIT after reboot", CycleAccessState.BLOCKED_WAIT, recovered.currentState)
        assertTrue(recovered.isCooldownActive(tReboot, eReboot))
        assertFalse(recovered.isAllowedPhaseActive(tReboot, eReboot))
        assertEquals(180L, recovered.cooldownRemainingSeconds(tReboot, eReboot))
    }

    @Test
    fun `reboot after mode A cycle fully expires fails closed to ready to use`() {
        val tStart = 1_000_000_000L
        val eStart = 50_000L
        val cycle = AppAccessCycle(
            packageName = instagramPkg,
            isEnabled = true,
            restrictionMode = RestrictionMode.MODE_A_BLOCK_FIRST,
            currentState = CycleAccessState.IN_USE_WINDOW,
            modeABlockMinutes = 5,
            modeAAllowMinutes = 5,
            allowedStartMillis = tStart,
            allowedDeadlineMillis = tStart + 300_000L,
            allowedStartElapsedRealtime = eStart
        )

        // Device reboots 15 minutes later (both wait and allowed window expired)
        val tReboot = tStart + 900_000L
        val eReboot = 10_000L

        val recovered = cycleEngine.evaluateOnStartupOrReboot(
            cycle,
            currentTimeMillis = tReboot,
            currentElapsedRealtime = eReboot
        )

        assertEquals("Must fail closed to READY_TO_USE", CycleAccessState.READY_TO_USE, recovered.currentState)
        assertFalse("Must NOT be allowed", recovered.isAllowedPhaseActive(tReboot, eReboot))
    }
}

