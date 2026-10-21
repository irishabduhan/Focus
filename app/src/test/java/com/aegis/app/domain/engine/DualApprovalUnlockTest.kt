 package com.aegis.app.domain.engine

import com.aegis.app.domain.model.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class DualApprovalUnlockTest {

    private lateinit var evaluator: ScheduleEvaluator

    @Before
    fun setup() {
        evaluator = ScheduleEvaluator()
    }

    @Test
    fun `valid temporary authorization overrides blocked schedule for authorized package`() {
        val schedule = AppSchedule(
            packageName = "com.instagram.android",
            appName = "Instagram",
            allowedWindows = emptyList() // Normally blocked 24/7
        )

        val nowMillis = System.currentTimeMillis()
        val auth = TemporaryAuthorization(
            authorizationId = "auth_123",
            requestId = "req_456",
            ownerUid = "owner_789",
            allowedPackages = setOf("com.instagram.android"),
            activatedAtMillis = nowMillis,
            expiresAtMillis = nowMillis + (1800 * 1000L),
            activationElapsedRealtime = 100000L,
            durationSeconds = 1800L
        )

        val result = evaluator.isAppAllowed(
            packageName = "com.instagram.android",
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            temporaryAuthorization = auth,
            currentTimeMillis = nowMillis + 60000L, // 1 minute into unlock
            currentElapsedRealtime = 160000L
        )

        assertTrue("Should be TemporarilyUnlocked", result is AccessResult.TemporarilyUnlocked)
        val unlocked = result as AccessResult.TemporarilyUnlocked
        assertEquals("Instagram", unlocked.appName)
        assertTrue("Remaining seconds should be around 1740s", unlocked.remainingSeconds in 1700..1800)
    }

    @Test
    fun `temporary authorization does not unlock packages outside authorized set`() {
        val scheduleInstagram = AppSchedule(
            packageName = "com.instagram.android",
            appName = "Instagram",
            allowedWindows = emptyList()
        )
        val scheduleYoutube = AppSchedule(
            packageName = "com.google.android.youtube",
            appName = "YouTube",
            allowedWindows = emptyList()
        )

        val nowMillis = System.currentTimeMillis()
        val auth = TemporaryAuthorization(
            authorizationId = "auth_123",
            requestId = "req_456",
            ownerUid = "owner_789",
            allowedPackages = setOf("com.instagram.android"), // Only Instagram authorized
            activatedAtMillis = nowMillis,
            expiresAtMillis = nowMillis + (1800 * 1000L),
            activationElapsedRealtime = 100000L,
            durationSeconds = 1800L
        )

        val resultYoutube = evaluator.isAppAllowed(
            packageName = "com.google.android.youtube",
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(scheduleInstagram, scheduleYoutube),
            temporaryAuthorization = auth,
            currentTimeMillis = nowMillis + 60000L,
            currentElapsedRealtime = 160000L
        )

        assertTrue("YouTube must remain blocked", resultYoutube is AccessResult.Blocked)
    }

    @Test
    fun `expired temporary authorization restores normal restrictions`() {
        val schedule = AppSchedule(
            packageName = "com.instagram.android",
            appName = "Instagram",
            allowedWindows = emptyList()
        )

        val nowMillis = System.currentTimeMillis()
        val auth = TemporaryAuthorization(
            authorizationId = "auth_123",
            requestId = "req_456",
            ownerUid = "owner_789",
            allowedPackages = setOf("com.instagram.android"),
            activatedAtMillis = nowMillis - (1900 * 1000L),
            expiresAtMillis = nowMillis - (100 * 1000L), // Expired 100s ago
            activationElapsedRealtime = 100000L,
            durationSeconds = 1800L
        )

        val result = evaluator.isAppAllowed(
            packageName = "com.instagram.android",
            currentDateTime = LocalDateTime.now(),
            committedSchedules = listOf(schedule),
            temporaryAuthorization = auth,
            currentTimeMillis = nowMillis,
            currentElapsedRealtime = 2000000L
        )

        assertTrue("App must be Blocked after temporary authorization expires", result is AccessResult.Blocked)
    }

    @Test
    fun `monotonic clock tampering prevents extending authorization`() {
        val nowMillis = System.currentTimeMillis()
        val auth = TemporaryAuthorization(
            authorizationId = "auth_123",
            requestId = "req_456",
            ownerUid = "owner_789",
            allowedPackages = setOf("com.instagram.android"),
            activatedAtMillis = nowMillis,
            expiresAtMillis = nowMillis + (1800 * 1000L),
            activationElapsedRealtime = 100000L,
            durationSeconds = 1800L
        )

        // Simulate user rolling back wall clock by 1 hour, but elapsedRealtime advanced by 1801 seconds
        val tamperedWallClock = nowMillis - 3600_000L
        val realElapsed = 100000L + (1801 * 1000L) // > 1800s elapsed

        val isAuthorized = auth.isAppAuthorized(
            packageName = "com.instagram.android",
            currentTimeMillis = tamperedWallClock,
            currentElapsedRealtime = realElapsed
        )

        assertFalse("Tampered time must be rejected by monotonic check", isAuthorized)
    }

    @Test
    fun `userId validation and normalization tests`() {
        // Test normalization
        assertEquals("rishab_duhan", UserProfile.normalizeUserId("Rishab_Duhan"))
        assertEquals("sister_123", UserProfile.normalizeUserId("  Sister_123  "))

        // Test valid
        assertTrue(UserProfile.validateUserId("rishab_duhan") is UserIdValidationResult.Valid)
        assertTrue(UserProfile.validateUserId("mom_sunita") is UserIdValidationResult.Valid)
        assertTrue(UserProfile.validateUserId("sister_123") is UserIdValidationResult.Valid)

        // Test invalid lengths
        assertTrue(UserProfile.validateUserId("abc") is UserIdValidationResult.Invalid)
        assertTrue(UserProfile.validateUserId("this_userid_is_way_too_long_and_invalid") is UserIdValidationResult.Invalid)

        // Test invalid chars
        assertTrue(UserProfile.validateUserId("rishab-duhan") is UserIdValidationResult.Invalid) // Hyphen not allowed
        assertTrue(UserProfile.validateUserId("rishab.duhan") is UserIdValidationResult.Invalid) // Dot not allowed
        assertTrue(UserProfile.validateUserId("rishab@duhan") is UserIdValidationResult.Invalid) // At symbol not allowed
    }

    @Test
    fun `dual approval state transitions`() {
        val req = UnlockRequest(
            requestId = "req_1",
            ownerUid = "owner_uid",
            appPackageNames = listOf("com.instagram.android"),
            approverUids = listOf("mom_uid", "sister_uid"),
            status = UnlockRequestStatus.PENDING
        )

        assertTrue(req.canApproverAct("mom_uid"))
        assertTrue(req.canApproverAct("sister_uid"))
        assertFalse(req.canApproverAct("random_stranger"))
        assertFalse(req.canApproverAct("owner_uid"))

        // Simulate 1 approval
        val reqWithOne = req.copy(
            status = UnlockRequestStatus.ONE_APPROVAL_RECEIVED,
            approvals = mapOf("mom_uid" to ApprovalRecord(approverUid = "mom_uid", decision = ApproverDecision.APPROVE))
        )
        assertFalse("Mom cannot vote twice", reqWithOne.canApproverAct("mom_uid"))
        assertTrue("Sister can still vote", reqWithOne.canApproverAct("sister_uid"))
    }
}
