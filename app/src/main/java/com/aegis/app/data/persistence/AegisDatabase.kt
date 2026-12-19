package com.aegis.app.data.persistence

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Room database for Aegis.
 * Stores draft schedules, committed schedules, and commitment state.
 */
@Database(
    entities = [
        DraftScheduleEntity::class,
        CommittedScheduleEntity::class,
        CommitmentStateEntity::class,
        TemporaryAuthorizationEntity::class,
        AppAccessCycleEntity::class
    ],
    version = 7,
    exportSchema = false
)
@TypeConverters(ScheduleConverters::class)
abstract class AegisDatabase : RoomDatabase() {
    abstract fun draftScheduleDao(): DraftScheduleDao
    abstract fun committedScheduleDao(): CommittedScheduleDao
    abstract fun commitmentStateDao(): CommitmentStateDao
    abstract fun temporaryAuthorizationDao(): TemporaryAuthorizationDao
    abstract fun accessCycleDao(): AccessCycleDao

    companion object {
        @Volatile
        private var INSTANCE: AegisDatabase? = null

        fun getInstance(context: Context): AegisDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AegisDatabase::class.java,
                    "aegis_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
