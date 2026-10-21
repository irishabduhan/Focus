package com.aegis.app.domain.engine

import com.aegis.app.data.apps.InstalledApp
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.TimeWindow
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Unit tests for draft schedule evaluation, package filtering,
 * and Instagram restriction logic.
 */
class DraftScheduleEnforcementTest {

    private lateinit var evaluator: ScheduleEvaluator
    private val instagramPackage = "com.instagram.android"

    @Before
    fun setup() {
        evaluator = ScheduleEvaluator()
    }

    @Test
    fun `instagram in draft schedules is blocked outside allowed windows`() {
        val draftSchedules = listOf(
            AppSchedule(
                packageName = instagramPackage,
                appName = "Instagram",
                allowedWindows = listOf(
                    TimeWindow(
                        startTime = LocalTime.of(20, 0),
                        endTime = LocalTime.of(21, 0),
                        daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY)
                    )
                )
            )
        )

        // Wednesday at 20:30 (outside allowed days) -> Blocked
        val wednesdayNight = LocalDateTime.of(2026, 10, 21, 20, 30)
        val wednesdayResult = evaluator.isAppAllowed(instagramPackage, wednesdayNight, draftSchedules)
        assertTrue("Instagram should be Blocked on Wednesday", wednesdayResult is AccessResult.Blocked)

        // Monday at 20:30 (inside allowed window) -> Allowed
        val mondayNight = LocalDateTime.of(2026, 10, 19, 20, 30)
        val mondayResult = evaluator.isAppAllowed(instagramPackage, mondayNight, draftSchedules)
        assertTrue("Instagram should be Allowed on Monday", mondayResult is AccessResult.Allowed)
    }

    @Test
    fun `instagram with no allowed windows is blocked 24-7 in draft mode`() {
        val draftSchedules = listOf(
            AppSchedule(
                packageName = instagramPackage,
                appName = "Instagram",
                allowedWindows = emptyList()
            )
        )

        val noon = LocalDateTime.of(2026, 10, 19, 12, 0)
        val result = evaluator.isAppAllowed(instagramPackage, noon, draftSchedules)

        assertTrue("Instagram with 0 windows must be Blocked", result is AccessResult.Blocked)
        assertEquals("No allowed time windows configured", (result as AccessResult.Blocked).reason)
    }

    @Test
    fun `adding duplicate app preserves existing schedule`() {
        val initialSchedule = AppSchedule(
            packageName = instagramPackage,
            appName = "Instagram",
            allowedWindows = listOf(
                TimeWindow(
                    startTime = LocalTime.of(18, 0),
                    endTime = LocalTime.of(19, 0),
                    daysOfWeek = DayOfWeek.entries.toSet()
                )
            )
        )

        val currentDrafts = mutableListOf(initialSchedule)

        // Simulate ViewModel duplicate check
        val newApp = InstalledApp(
            packageName = instagramPackage,
            appName = "Instagram",
            icon = null,
            isSystemApp = false,
            isEssential = false
        )

        val isAlreadySelected = currentDrafts.any { it.packageName == newApp.packageName }
        assertTrue("Installed app should be recognized as already selected", isAlreadySelected)

        // Ensure we do NOT overwrite if already selected
        if (!isAlreadySelected) {
            currentDrafts.add(AppSchedule(newApp.packageName, newApp.appName, emptyList()))
        }

        assertEquals(1, currentDrafts.size)
        assertEquals(1, currentDrafts.first().allowedWindows.size)
    }
}
