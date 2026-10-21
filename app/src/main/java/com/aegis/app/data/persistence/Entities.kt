package com.aegis.app.data.persistence

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.aegis.app.domain.model.AppAccessCycle
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CycleAccessState
import com.aegis.app.domain.model.CycleRestorePolicy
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
    val currentState: String = "LOCKED_IDLE",
    val cycleDurationMinutes: Int = 5,
    val cycleStartMillis: Long = 0L,
    val cycleStartElapsedRealtime: Long = -1L,
    val blockedDeadlineMillis: Long = 0L,
    val allowedDeadlineMillis: Long = 0L,
    val blockedStartElapsedRealtime: Long = -1L,
    val allowedStartElapsedRealtime: Long = -1L,
    val lastLaunchAttemptMillis: Long = 0L,
    val restorePolicy: String = "RESTORE_SCHEDULE",
    val durationSeconds: Long = 300L,
    val windowStartMillis: Long = 0L,
    val windowStartElapsedRealtime: Long = -1L,
    val windowExpiryMillis: Long = 0L,
    val lastAccessGrantMillis: Long = 0L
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
    val allowedWindowsJson: String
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
            allowedWindows = jsonToTimeWindows(entity.allowedWindowsJson)
        )
    }

    fun scheduleToCommittedEntity(schedule: AppSchedule): CommittedScheduleEntity {
        return CommittedScheduleEntity(
            packageName = schedule.packageName,
            appName = schedule.appName,
            allowedWindowsJson = timeWindowsToJson(schedule.allowedWindows)
        )
    }

    fun cycleEntityToModel(entity: AppAccessCycleEntity): AppAccessCycle {
        return AppAccessCycle(
            packageName = entity.packageName,
            isEnabled = entity.isEnabled,
            currentState = runCatching { CycleAccessState.valueOf(entity.currentState) }
                .getOrDefault(CycleAccessState.LOCKED_IDLE),
            cycleDurationMinutes = entity.cycleDurationMinutes,
            cycleStartMillis = entity.cycleStartMillis,
            cycleStartElapsedRealtime = entity.cycleStartElapsedRealtime,
            blockedDeadlineMillis = entity.blockedDeadlineMillis,
            allowedDeadlineMillis = entity.allowedDeadlineMillis,
            blockedStartElapsedRealtime = entity.blockedStartElapsedRealtime,
            allowedStartElapsedRealtime = entity.allowedStartElapsedRealtime,
            lastLaunchAttemptMillis = entity.lastLaunchAttemptMillis,
            restorePolicy = runCatching { CycleRestorePolicy.valueOf(entity.restorePolicy) }
                .getOrDefault(CycleRestorePolicy.RESTORE_SCHEDULE),
            durationSeconds = entity.durationSeconds,
            windowStartMillis = entity.windowStartMillis,
            windowStartElapsedRealtime = entity.windowStartElapsedRealtime,
            windowExpiryMillis = entity.windowExpiryMillis,
            lastAccessGrantMillis = entity.lastAccessGrantMillis
        )
    }

    fun cycleModelToEntity(model: AppAccessCycle): AppAccessCycleEntity {
        return AppAccessCycleEntity(
            packageName = model.packageName,
            isEnabled = model.isEnabled,
            currentState = model.currentState.name,
            cycleDurationMinutes = model.cycleDurationMinutes,
            cycleStartMillis = model.cycleStartMillis,
            cycleStartElapsedRealtime = model.cycleStartElapsedRealtime,
            blockedDeadlineMillis = model.blockedDeadlineMillis,
            allowedDeadlineMillis = model.allowedDeadlineMillis,
            blockedStartElapsedRealtime = model.blockedStartElapsedRealtime,
            allowedStartElapsedRealtime = model.allowedStartElapsedRealtime,
            lastLaunchAttemptMillis = model.lastLaunchAttemptMillis,
            restorePolicy = model.restorePolicy.name,
            durationSeconds = model.durationSeconds,
            windowStartMillis = model.windowStartMillis,
            windowStartElapsedRealtime = model.windowStartElapsedRealtime,
            windowExpiryMillis = model.windowExpiryMillis,
            lastAccessGrantMillis = model.lastAccessGrantMillis
        )
    }
}
