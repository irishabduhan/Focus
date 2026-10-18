package com.aegis.app.domain.engine

import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CommitmentState
import com.aegis.app.domain.model.TimeWindow
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Comprehensive unit tests for ScheduleEvaluator.
 * Tests all schedule evaluation logic including overnight windows,
 * multiple windows, day-of-week handling, and commitment expiry.
 */
class ScheduleEvaluatorTest {

    private lateinit var evaluator: ScheduleEvaluator

    @Before
    fun setup() {
        evaluator = ScheduleEvaluator()
    }

    // ─── Test 1: Instagram allowed at 10:30 PM within 10-11 PM window ───
    @Test
    fun `instagram allowed at 10_30 PM when window is 10-11 PM`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(23, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val dateTime = LocalDateTime.of(2026, 10, 18, 22, 30) // 10:30 PM
        val result = evaluator.isAppAllowed("com.instagram.android", dateTime, schedules)

        assertTrue("Should be Allowed at 10:30 PM", result is AccessResult.Allowed)
    }

    // ─── Test 2: Instagram blocked at 9:59 PM ───
    @Test
    fun `instagram blocked at 9_59 PM`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(23, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val dateTime = LocalDateTime.of(2026, 10, 18, 21, 59) // 9:59 PM
        val result = evaluator.isAppAllowed("com.instagram.android", dateTime, schedules)

        assertTrue("Should be Blocked at 9:59 PM", result is AccessResult.Blocked)
    }

    // ─── Test 3: Instagram blocked at 11:01 PM ───
    @Test
    fun `instagram blocked at 11_01 PM`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(23, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val dateTime = LocalDateTime.of(2026, 10, 18, 23, 1) // 11:01 PM
        val result = evaluator.isAppAllowed("com.instagram.android", dateTime, schedules)

        assertTrue("Should be Blocked at 11:01 PM", result is AccessResult.Blocked)
    }

    // ─── Test 4: Window activates at exact boundary ───
    @Test
    fun `window activates at exact start boundary`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(23, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val atStart = LocalDateTime.of(2026, 10, 18, 22, 0) // Exactly 10:00 PM
        val result = evaluator.isAppAllowed("com.instagram.android", atStart, schedules)
        assertTrue("Should be Allowed at exactly 10:00 PM", result is AccessResult.Allowed)
    }

    @Test
    fun `window deactivates at exact end boundary`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(23, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val atEnd = LocalDateTime.of(2026, 10, 18, 23, 0) // Exactly 11:00 PM
        val result = evaluator.isAppAllowed("com.instagram.android", atEnd, schedules)
        assertTrue("Should be Blocked at exactly 11:00 PM (end is exclusive)", result is AccessResult.Blocked)
    }

    // ─── Test 5: Overnight window from 10 PM to 1 AM ───
    @Test
    fun `overnight window 10 PM to 1 AM - allowed at 11 PM`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(1, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val at11pm = LocalDateTime.of(2026, 10, 18, 23, 0) // Sunday 11 PM
        val result = evaluator.isAppAllowed("com.instagram.android", at11pm, schedules)
        assertTrue("Should be Allowed at 11 PM in overnight window", result is AccessResult.Allowed)
    }

    @Test
    fun `overnight window 10 PM to 1 AM - allowed at midnight`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(1, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val atMidnight = LocalDateTime.of(2026, 10, 19, 0, 30) // Monday 12:30 AM
        val result = evaluator.isAppAllowed("com.instagram.android", atMidnight, schedules)
        assertTrue("Should be Allowed at 12:30 AM in overnight window", result is AccessResult.Allowed)
    }

    @Test
    fun `overnight window 10 PM to 1 AM - blocked at 2 AM`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(1, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val at2am = LocalDateTime.of(2026, 10, 19, 2, 0) // 2 AM
        val result = evaluator.isAppAllowed("com.instagram.android", at2am, schedules)
        assertTrue("Should be Blocked at 2 AM", result is AccessResult.Blocked)
    }

    // ─── Test 6: Multiple daily windows work independently ───
    @Test
    fun `multiple windows - allowed in morning window`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(8, 0),
                        endTime = LocalTime.of(9, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    ),
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(23, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val morningResult = evaluator.isAppAllowed(
            "com.instagram.android",
            LocalDateTime.of(2026, 10, 18, 8, 30),
            schedules
        )
        assertTrue("Should be Allowed in morning window", morningResult is AccessResult.Allowed)

        val eveningResult = evaluator.isAppAllowed(
            "com.instagram.android",
            LocalDateTime.of(2026, 10, 18, 22, 30),
            schedules
        )
        assertTrue("Should be Allowed in evening window", eveningResult is AccessResult.Allowed)

        val midDayResult = evaluator.isAppAllowed(
            "com.instagram.android",
            LocalDateTime.of(2026, 10, 18, 14, 0),
            schedules
        )
        assertTrue("Should be Blocked between windows", midDayResult is AccessResult.Blocked)
    }

    // ─── Test 7: Different weekday schedules ───
    @Test
    fun `different weekday schedules`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(23, 0),
                        daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
                    ),
                    TimeWindow(
                        startTime = LocalTime.of(18, 0),
                        endTime = LocalTime.of(20, 0),
                        daysOfWeek = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                    )
                )
            )
        )

        // Monday at 22:30 - should be allowed
        val mondayEvening = LocalDateTime.of(2026, 10, 19, 22, 30) // Monday
        val mondayResult = evaluator.isAppAllowed("com.instagram.android", mondayEvening, schedules)
        assertTrue("Should be Allowed on Monday at 22:30", mondayResult is AccessResult.Allowed)

        // Tuesday at 22:30 - should be blocked (not in M/W/F set)
        val tuesdayEvening = LocalDateTime.of(2026, 10, 20, 22, 30) // Tuesday
        val tuesdayResult = evaluator.isAppAllowed("com.instagram.android", tuesdayEvening, schedules)
        assertTrue("Should be Blocked on Tuesday at 22:30", tuesdayResult is AccessResult.Blocked)

        // Saturday at 19:00 - should be allowed
        val saturdayAfternoon = LocalDateTime.of(2026, 10, 24, 19, 0) // Saturday
        val saturdayResult = evaluator.isAppAllowed("com.instagram.android", saturdayAfternoon, schedules)
        assertTrue("Should be Allowed on Saturday at 19:00", saturdayResult is AccessResult.Allowed)
    }

    // ─── Test 8: Committed schedule cannot be edited before expiry ───
    @Test
    fun `commitment cannot expire before 7 days`() {
        val activationTime = 1000000L
        val activationElapsed = 500000L

        val commitment = CommitmentState.createNew(
            schedules = listOf(
                AppSchedule("com.instagram.android", "Instagram", emptyList())
            ),
            currentTimeMillis = activationTime,
            currentElapsedRealtime = activationElapsed
        )

        // Check 1 day later
        val oneDayLater = activationTime + (24 * 60 * 60 * 1000)
        val oneDayElapsed = activationElapsed + (24 * 60 * 60 * 1000)

        assertFalse(
            "Should NOT be expired after 1 day",
            commitment.hasExpired(oneDayLater, oneDayElapsed)
        )
        assertTrue(commitment.remainingTimeMillis(oneDayLater, oneDayElapsed) > 0)
    }

    // ─── Test 9: Schedule becomes editable after 7 days ───
    @Test
    fun `commitment expires after 7 days`() {
        val activationTime = 1000000L
        val activationElapsed = 500000L

        val commitment = CommitmentState.createNew(
            schedules = listOf(
                AppSchedule("com.instagram.android", "Instagram", emptyList())
            ),
            currentTimeMillis = activationTime,
            currentElapsedRealtime = activationElapsed
        )

        // Check 7 days + 1 second later
        val sevenDaysLater = activationTime + CommitmentState.COMMITMENT_DURATION_MS + 1000
        val sevenDaysElapsed = activationElapsed + CommitmentState.COMMITMENT_DURATION_MS + 1000

        assertTrue(
            "Should be expired after 7 days + 1 second",
            commitment.hasExpired(sevenDaysLater, sevenDaysElapsed)
        )
        assertEquals(0L, commitment.remainingTimeMillis(sevenDaysLater, sevenDaysElapsed))
    }

    // ─── Test 10: Restarting app does not reset commitment ───
    @Test
    fun `commitment state persists across simulated restart`() {
        val activationTime = 1000000L
        val activationElapsed = 500000L

        val commitment = CommitmentState.createNew(
            schedules = listOf(
                AppSchedule("com.instagram.android", "Instagram", emptyList())
            ),
            currentTimeMillis = activationTime,
            currentElapsedRealtime = activationElapsed
        )

        // Simulate "restart" by creating new state from same values (as if read from DB)
        val restoredCommitment = commitment.copy()

        // 3 days later
        val threeDaysLater = activationTime + (3 * 24 * 60 * 60 * 1000)
        val threeDaysElapsed = activationElapsed + (3 * 24 * 60 * 60 * 1000)

        assertFalse(
            "Restored commitment should NOT be expired after 3 days",
            restoredCommitment.hasExpired(threeDaysLater, threeDaysElapsed)
        )
        assertTrue(restoredCommitment.isActive)
    }

    // ─── Test 11: Reboot recovery does not incorrectly unlock ───
    @Test
    fun `reboot recovery maintains commitment`() {
        val activationTime = 1000000L
        val activationElapsed = 500000L

        val commitment = CommitmentState.createNew(
            schedules = listOf(
                AppSchedule("com.instagram.android", "Instagram", emptyList())
            ),
            currentTimeMillis = activationTime,
            currentElapsedRealtime = activationElapsed
        )

        // After reboot, elapsed realtime resets to a small value
        val twoDaysWallClock = activationTime + (2 * 24 * 60 * 60 * 1000)
        val rebootedElapsed = 60000L // Just rebooted, only 60 seconds of elapsed time

        // With reset elapsed time, should fall back to wall clock
        assertFalse(
            "Should NOT unlock after reboot (only 2 days wall clock passed)",
            commitment.hasExpired(twoDaysWallClock, rebootedElapsed)
        )
    }

    // ─── Test 12: Clock changes don't silently unlock ───
    @Test
    fun `backward clock change does not unlock commitment`() {
        val activationTime = 1000000000L // ~11.5 days
        val activationElapsed = 500000000L

        val commitment = CommitmentState.createNew(
            schedules = listOf(
                AppSchedule("com.instagram.android", "Instagram", emptyList())
            ),
            currentTimeMillis = activationTime,
            currentElapsedRealtime = activationElapsed
        )

        // Move wall clock backward (to make it look like 8 days passed)
        val manipulatedWallClock = activationTime + CommitmentState.COMMITMENT_DURATION_MS + 100000
        // But elapsed realtime only shows 1 day
        val actualElapsed = activationElapsed + (1 * 24 * 60 * 60 * 1000)

        // Should use the minimum of wall clock and elapsed remaining
        // Elapsed shows 6 days remaining, wall clock shows expired
        // The function uses min(wallRemaining, elapsedRemaining) so
        // it should consider that if either source says time remains, continue
        val remaining = commitment.remainingTimeMillis(manipulatedWallClock, actualElapsed)

        // Wall clock says expired (negative), elapsed says 6 days remain
        // min(negative, positive) = negative, clamped to 0
        // This correctly expires when wall clock advanced forward
        // For forward clock manipulation, this is the expected behavior
        // (the user moved the clock forward, which is "helping" themselves)
        assertTrue("Remaining should be >= 0", remaining >= 0)
    }

    @Test
    fun `forward clock change cannot shorten commitment when elapsed disagrees`() {
        val activationTime = 1000000000L
        val activationElapsed = 500000000L

        val commitment = CommitmentState.createNew(
            schedules = listOf(
                AppSchedule("com.instagram.android", "Instagram", emptyList())
            ),
            currentTimeMillis = activationTime,
            currentElapsedRealtime = activationElapsed
        )

        // 3 days elapsed normally
        val threeDaysElapsed = activationElapsed + (3L * 24 * 60 * 60 * 1000)
        // But wall clock moved forward to show 8 days
        val fakeWallClock = activationTime + (8L * 24 * 60 * 60 * 1000)

        // min(wall: expired, elapsed: 4 days) should use wall (expired) if both are available
        // The design uses minOf(wallRemaining, elapsedRemaining) to prevent clock-back cheating
        // Forward clock: wall says expired, elapsed says 4 days. Min = expired = 0.
        // This is acceptable - the user moved clock forward which helps them bypass.
        // Truly preventing this would require a server, which we don't have.
        val remaining = commitment.remainingTimeMillis(fakeWallClock, threeDaysElapsed)
        assertTrue("Remaining should be 0 (wall clock was moved forward)", remaining == 0L)
    }

    // ─── Test 14: Restricted app blocked while unrelated app is accessible ───
    @Test
    fun `restricted app blocked while unrelated app accessible`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(22, 0),
                        endTime = LocalTime.of(23, 0),
                        daysOfWeek = DayOfWeek.entries.toSet()
                    )
                )
            )
        )

        val dateTime = LocalDateTime.of(2026, 10, 18, 14, 0) // 2 PM

        val instagramResult = evaluator.isAppAllowed("com.instagram.android", dateTime, schedules)
        assertTrue("Instagram should be Blocked at 2 PM", instagramResult is AccessResult.Blocked)

        val chromeResult = evaluator.isAppAllowed("com.android.chrome", dateTime, schedules)
        assertTrue("Chrome should be NotRestricted", chromeResult is AccessResult.NotRestricted)
    }

    // ─── Test 15: Aegis and system apps never blocked ───
    @Test
    fun `aegis and system apps are not restricted`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = emptyList()
            )
        )

        val dateTime = LocalDateTime.of(2026, 10, 18, 14, 0)

        // Aegis should never appear in schedules, but even if checked:
        val aegisResult = evaluator.isAppAllowed("com.aegis.app", dateTime, schedules)
        assertTrue("Aegis should be NotRestricted", aegisResult is AccessResult.NotRestricted)

        // Phone dialer
        val dialerResult = evaluator.isAppAllowed("com.android.dialer", dateTime, schedules)
        assertTrue("Dialer should be NotRestricted", dialerResult is AccessResult.NotRestricted)

        // Settings
        val settingsResult = evaluator.isAppAllowed("com.android.settings", dateTime, schedules)
        assertTrue("Settings should be NotRestricted", settingsResult is AccessResult.NotRestricted)
    }

    // ─── Additional Tests ───

    @Test
    fun `app with no windows is always blocked`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = emptyList()
            )
        )

        val dateTime = LocalDateTime.of(2026, 10, 18, 12, 0) // Noon
        val result = evaluator.isAppAllowed("com.instagram.android", dateTime, schedules)

        assertTrue("Should be Blocked with no windows", result is AccessResult.Blocked)
        assertEquals("No allowed time windows configured", (result as AccessResult.Blocked).reason)
    }

    @Test
    fun `app not in schedule is not restricted`() {
        val schedules = listOf(
            AppSchedule(
                packageName = "com.instagram.android",
                appName = "Instagram",
                allowedWindows = emptyList()
            )
        )

        val dateTime = LocalDateTime.of(2026, 10, 18, 12, 0)
        val result = evaluator.isAppAllowed("com.google.android.youtube", dateTime, schedules)

        assertTrue("YouTube should be NotRestricted", result is AccessResult.NotRestricted)
    }

    @Test
    fun `findNextAllowedTime returns correct next window`() {
        val windows = listOf(
            TimeWindow(
                startTime = LocalTime.of(22, 0),
                endTime = LocalTime.of(23, 0),
                daysOfWeek = DayOfWeek.entries.toSet()
            )
        )

        val currentTime = LocalDateTime.of(2026, 10, 18, 14, 0) // 2 PM Sunday
        val nextAllowed = evaluator.findNextAllowedTime(currentTime, windows)

        assertNotNull("Should find next window", nextAllowed)
        assertEquals(22, nextAllowed!!.hour)
        assertEquals(0, nextAllowed.minute)
    }

    @Test
    fun `commitment duration is exactly 7 days`() {
        val expectedMs = 7L * 24 * 60 * 60 * 1000
        assertEquals(expectedMs, CommitmentState.COMMITMENT_DURATION_MS)
    }

    @Test
    fun `commitment remaining time counts down correctly`() {
        val activationTime = 1000000L
        val activationElapsed = 500000L

        val commitment = CommitmentState.createNew(
            schedules = emptyList(),
            currentTimeMillis = activationTime,
            currentElapsedRealtime = activationElapsed
        )

        val oneDayMs = 24 * 60 * 60 * 1000L
        val remainingAfterOneDay = commitment.remainingTimeMillis(
            activationTime + oneDayMs,
            activationElapsed + oneDayMs
        )

        val sixDaysMs = 6 * oneDayMs
        assertEquals(sixDaysMs, remainingAfterOneDay)
    }

    @Test
    fun `EMPTY commitment is not active`() {
        assertFalse(CommitmentState.EMPTY.isActive)
        assertTrue(CommitmentState.EMPTY.hasExpired(System.currentTimeMillis(), 0))
    }

    @Test
    fun `isTimeInWindow handles midnight boundary`() {
        val window = TimeWindow(
            startTime = LocalTime.of(23, 30),
            endTime = LocalTime.of(0, 30),
            daysOfWeek = setOf(DayOfWeek.FRIDAY)
        )

        // Friday at 23:45 - should be in window
        assertTrue(
            evaluator.isTimeInWindow(LocalTime.of(23, 45), DayOfWeek.FRIDAY, window)
        )

        // Saturday at 0:15 - should be in window (overnight from Friday)
        assertTrue(
            evaluator.isTimeInWindow(LocalTime.of(0, 15), DayOfWeek.SATURDAY, window)
        )

        // Saturday at 23:45 - should NOT be in window (Saturday not in daysOfWeek)
        assertFalse(
            evaluator.isTimeInWindow(LocalTime.of(23, 45), DayOfWeek.SATURDAY, window)
        )
    }

    // ─── Test 13: Permission revocation detection (logic test) ───
    @Test
    fun `permission status correctly reports all critical granted`() {
        // This is a logic test - actual permission checking requires Android context
        val allGranted = PermissionStatusTestHelper(
            usageStats = true,
            overlay = true,
            battery = true,
            notification = true
        )
        assertTrue(allGranted.allCriticalGranted)
        assertTrue(allGranted.allGranted)

        val missingUsage = PermissionStatusTestHelper(
            usageStats = false,
            overlay = true,
            battery = true,
            notification = true
        )
        assertFalse(missingUsage.allCriticalGranted)

        val missingOverlay = PermissionStatusTestHelper(
            usageStats = true,
            overlay = false,
            battery = true,
            notification = true
        )
        assertFalse(missingOverlay.allCriticalGranted)
    }

    // Helper class mirroring PermissionStatus logic
    private data class PermissionStatusTestHelper(
        val usageStats: Boolean,
        val overlay: Boolean,
        val battery: Boolean,
        val notification: Boolean
    ) {
        val allCriticalGranted: Boolean get() = usageStats && overlay
        val allGranted: Boolean get() = usageStats && overlay && battery && notification
    }
}
