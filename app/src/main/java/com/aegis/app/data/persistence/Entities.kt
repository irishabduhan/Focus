package com.aegis.app.data.persistence

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.aegis.app.domain.model.AppAccessCycle
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CycleAccessState
import com.aegis.app.domain.model.CycleRestorePolicy
import com.aegis.app.domain.model.RestrictionMode
import com.aegis.app.domain.model.TimeWindow
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Room entity for persisting app access cycle configurations.
 */
@Entity(tableName = "app_access_cycles")
data class AppAccessCycleEntity(
    @PrimaryKey
    val packageName: String,
    val isEnabled: Boolean = false,
    val restrictionMode: String = "MODE_B_USE_FIRST",
    val currentState: String = "READY_TO_USE",
    val allowedDurationMinutes: Int = 5,
    val blockedDurationMinutes: Int = 5,
    val modeABlockMinutes: Int = 5,
    val modeAAllowMinutes: Int = 5,
    val modeBAllowMinutes: Int = 5,
    val modeBBlockMinutes: Int = 5,
    val allowedStartMillis: Long = 0L,
    val allowedDeadlineMillis: Long = 0L,
    val allowedStartElapsedRealtime: Long = -1L,
    val cooldownStartMillis: Long = 0L,
    val cooldownDeadlineMillis: Long = 0L,
    val cooldownStartElapsedRealtime: Long = -1L,
    val lastLaunchAttemptMillis: Long = 0L,
    val lastAccessGrantMillis: Long = 0L,
    val restorePolicy: String = "RESTORE_SCHEDULE",

    // Legacy fields for backward compatibility
    val cycleDurationMinutes: Int = 5,
    val cycleStartMillis: Long = 0L,
    val cycleStartElapsedRealtime: Long = -1L,
    val blockedDeadlineMillis: Long = 0L,
    val blockedStartElapsedRealtime: Long = -1L,
    val durationSeconds: Long = 300L,
    val windowStartMillis: Long = 0L,
    val windowStartElapsedRealtime: Long = -1L,
    val windowExpiryMillis: Long = 0L
)

/**
 * Room entity for persisting app schedules.
 * Stores draft schedules that haven't yet been committed.
 */
@Entity(tableName = "draft_schedules")
@TypeConverters(ScheduleConverters::class)
data class DraftScheduleEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val allowedWindowsJson: String, // Serialized List<TimeWindowData>
    val isSelected: Boolean = true,
    val lastModified: Long = System.currentTimeMillis()
)

/**
 * Room entity for persisting the committed schedule snapshot.
 * This is the immutable record that cannot be modified until expiry.
 */
@Entity(tableName = "committed_schedules")
@TypeConverters(ScheduleConverters::class)
data class CommittedScheduleEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val allowedWindowsJson: String,
    val activationTimeMillis: Long = 0L,
    val activationElapsedRealtime: Long = -1L,
    val expiryTimeMillis: Long = 0L,
    val lastValidatedElapsedRealtime: Long = -1L
)

/**
 * Room entity for the commitment state.
 */
@Entity(tableName = "commitment_state")
data class CommitmentStateEntity(
    @PrimaryKey
    val id: Int = 1, // Singleton
    val isActive: Boolean = false,
    val activationTimeMillis: Long = 0L,
    val activationElapsedRealtime: Long = -1L,
    val expiryTimeMillis: Long = 0L,
    val lastValidatedElapsedRealtime: Long = -1L
)

/**
 * Room entity for persisting active temporary unlock authorization.
 * Supports reboot resilience and process recovery without permitting extensions.
 */
@Entity(tableName = "temporary_authorizations")
data class TemporaryAuthorizationEntity(
    @PrimaryKey
    val id: Int = 1, // Singleton current active authorization
    val authorizationId: String = "",
    val requestId: String = "",
    val ownerUid: String = "",
    val allowedPackagesJson: String = "", // JSON list of package names
    val activatedAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val activationElapsedRealtime: Long = -1L,
    val durationSeconds: Long = 1800L
)

/**
 * Serializable time window data for JSON storage.
 */
data class TimeWindowData(
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val days: List<Int> // DayOfWeek ordinals (1=Monday, 7=Sunday)
)

/**
 * Type converters for Room database.
 */
class ScheduleConverters {
    private val gson = Gson()

    @TypeConverter
    fun timeWindowsToJson(windows: List<TimeWindow>): String {
        val data = windows.map { window ->
            TimeWindowData(
                startHour = window.startTime.hour,
                startMinute = window.startTime.minute,
                endHour = window.endTime.hour,
                endMinute = window.endTime.minute,
                days = window.daysOfWeek.map { it.value }
            )
        }
        return gson.toJson(data)
    }

    @TypeConverter
    fun jsonToTimeWindows(json: String): List<TimeWindow> {
        val type = object : TypeToken<List<TimeWindowData>>() {}.type
        val data: List<TimeWindowData> = gson.fromJson(json, type) ?: emptyList()
        return data.map { d ->
            TimeWindow(
                startTime = LocalTime.of(d.startHour, d.startMinute),
                endTime = LocalTime.of(d.endHour, d.endMinute),
                daysOfWeek = d.days.map { DayOfWeek.of(it) }.toSet()
            )
        }
    }

    fun draftEntityToSchedule(entity: DraftScheduleEntity): AppSchedule {
        return AppSchedule(
            packageName = entity.packageName,
            appName = entity.appName,
            allowedWindows = jsonToTimeWindows(entity.allowedWindowsJson)
        )
    }

    fun scheduleToDraftEntity(schedule: AppSchedule): DraftScheduleEntity {
        return DraftScheduleEntity(
            packageName = schedule.packageName,
            appName = schedule.appName,
            allowedWindowsJson = timeWindowsToJson(schedule.allowedWindows)
        )
    }

    fun committedEntityToSchedule(entity: CommittedScheduleEntity): AppSchedule {
        return AppSchedule(
            packageName = entity.packageName,
            appName = entity.appName,
            allowedWindows = jsonToTimeWindows(entity.allowedWindowsJson),
            activationTimeMillis = entity.activationTimeMillis,
            activationElapsedRealtime = entity.activationElapsedRealtime,
            expiryTimeMillis = entity.expiryTimeMillis,
            lastValidatedElapsedRealtime = entity.lastValidatedElapsedRealtime
        )
    }

    fun scheduleToCommittedEntity(schedule: AppSchedule): CommittedScheduleEntity {
        return CommittedScheduleEntity(
            packageName = schedule.packageName,
            appName = schedule.appName,
            allowedWindowsJson = timeWindowsToJson(schedule.allowedWindows),
            activationTimeMillis = schedule.activationTimeMillis,
            activationElapsedRealtime = schedule.activationElapsedRealtime,
            expiryTimeMillis = schedule.expiryTimeMillis,
            lastValidatedElapsedRealtime = schedule.lastValidatedElapsedRealtime
        )
    }

    fun cycleEntityToModel(entity: AppAccessCycleEntity): AppAccessCycle {
        val mode = runCatching { RestrictionMode.valueOf(entity.restrictionMode) }
            .getOrDefault(RestrictionMode.MODE_B_USE_FIRST)

        val rawState = runCatching { CycleAccessState.valueOf(entity.currentState) }
            .getOrDefault(CycleAccessState.READY_TO_USE)
        val state = when (rawState) {
            CycleAccessState.LOCKED_IDLE -> CycleAccessState.READY_TO_USE
            CycleAccessState.TEMPORARILY_ALLOWED -> CycleAccessState.IN_USE_WINDOW
            CycleAccessState.BLOCKED_WAIT -> if (mode == RestrictionMode.MODE_B_USE_FIRST) CycleAccessState.COOLDOWN else CycleAccessState.BLOCKED_WAIT
            CycleAccessState.RELOCKED -> CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT
            else -> rawState
        }

        val modeABlock = if (entity.modeABlockMinutes > 0) entity.modeABlockMinutes else entity.blockedDurationMinutes.coerceAtLeast(1)
        val modeAAllow = if (entity.modeAAllowMinutes > 0) entity.modeAAllowMinutes else entity.allowedDurationMinutes.coerceAtLeast(1)
        val modeBAllow = if (entity.modeBAllowMinutes > 0) entity.modeBAllowMinutes else entity.allowedDurationMinutes.coerceAtLeast(1)
        val modeBBlock = if (entity.modeBBlockMinutes > 0) entity.modeBBlockMinutes else entity.blockedDurationMinutes.coerceAtLeast(1)

        val allowedMinutes = if (mode == RestrictionMode.MODE_A_BLOCK_FIRST) modeAAllow else modeBAllow
        val blockedMinutes = if (mode == RestrictionMode.MODE_A_BLOCK_FIRST) modeABlock else modeBBlock

        val cdDeadline = if (entity.cooldownDeadlineMillis > 0L) entity.cooldownDeadlineMillis else entity.blockedDeadlineMillis
        val cdElapsed = if (entity.cooldownStartElapsedRealtime > 0L) entity.cooldownStartElapsedRealtime else entity.blockedStartElapsedRealtime
        val cdStart = if (entity.cooldownStartMillis > 0L) entity.cooldownStartMillis else 0L

        val alStart = if (entity.allowedStartMillis > 0L) entity.allowedStartMillis else entity.cycleStartMillis
        val alElapsed = if (entity.allowedStartElapsedRealtime > 0L) entity.allowedStartElapsedRealtime else entity.allowedStartElapsedRealtime
        val alDeadline = if (entity.allowedDeadlineMillis > 0L) entity.allowedDeadlineMillis else entity.windowExpiryMillis

        return AppAccessCycle(
            packageName = entity.packageName,
            isEnabled = entity.isEnabled,
            restrictionMode = mode,
            currentState = state,
            allowedDurationMinutes = allowedMinutes,
            blockedDurationMinutes = blockedMinutes,
            modeABlockMinutes = modeABlock,
            modeAAllowMinutes = modeAAllow,
            modeBAllowMinutes = modeBAllow,
            modeBBlockMinutes = modeBBlock,
            allowedStartMillis = alStart,
            allowedDeadlineMillis = alDeadline,
            allowedStartElapsedRealtime = alElapsed,
            cooldownStartMillis = cdStart,
            cooldownDeadlineMillis = cdDeadline,
            cooldownStartElapsedRealtime = cdElapsed,
            lastLaunchAttemptMillis = entity.lastLaunchAttemptMillis,
            lastAccessGrantMillis = entity.lastAccessGrantMillis,
            restorePolicy = runCatching { CycleRestorePolicy.valueOf(entity.restorePolicy) }
                .getOrDefault(CycleRestorePolicy.RESTORE_SCHEDULE),
            cycleDurationMinutes = allowedMinutes,
            cycleStartMillis = alStart,
            cycleStartElapsedRealtime = alElapsed,
            blockedDeadlineMillis = cdDeadline,
            blockedStartElapsedRealtime = cdElapsed,
            durationSeconds = allowedMinutes * 60L,
            windowStartMillis = alStart,
            windowStartElapsedRealtime = alElapsed,
            windowExpiryMillis = alDeadline
        )
    }

    fun cycleModelToEntity(model: AppAccessCycle): AppAccessCycleEntity {
        return AppAccessCycleEntity(
            packageName = model.packageName,
            isEnabled = model.isEnabled,
            restrictionMode = model.restrictionMode.name,
            currentState = model.currentState.name,
            allowedDurationMinutes = model.allowedDurationMinutes,
            blockedDurationMinutes = model.blockedDurationMinutes,
            modeABlockMinutes = model.modeABlockMinutes,
            modeAAllowMinutes = model.modeAAllowMinutes,
            modeBAllowMinutes = model.modeBAllowMinutes,
            modeBBlockMinutes = model.modeBBlockMinutes,
            allowedStartMillis = model.allowedStartMillis,
            allowedDeadlineMillis = model.allowedDeadlineMillis,
            allowedStartElapsedRealtime = model.allowedStartElapsedRealtime,
            cooldownStartMillis = model.cooldownStartMillis,
            cooldownDeadlineMillis = model.cooldownDeadlineMillis,
            cooldownStartElapsedRealtime = model.cooldownStartElapsedRealtime,
            lastLaunchAttemptMillis = model.lastLaunchAttemptMillis,
            lastAccessGrantMillis = model.lastAccessGrantMillis,
            restorePolicy = model.restorePolicy.name,
            cycleDurationMinutes = model.allowedDurationMinutes,
            cycleStartMillis = model.allowedStartMillis,
            cycleStartElapsedRealtime = model.allowedStartElapsedRealtime,
            blockedDeadlineMillis = model.cooldownDeadlineMillis,
            blockedStartElapsedRealtime = model.cooldownStartElapsedRealtime,
            durationSeconds = model.allowedDurationMinutes * 60L,
            windowStartMillis = model.allowedStartMillis,
            windowStartElapsedRealtime = model.allowedStartElapsedRealtime,
            windowExpiryMillis = model.allowedDeadlineMillis
        )
    }
}
