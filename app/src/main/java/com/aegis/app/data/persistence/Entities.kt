package com.aegis.app.data.persistence

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.TimeWindow
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.time.DayOfWeek
import java.time.LocalTime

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
}
