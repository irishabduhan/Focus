package com.aegis.app.data.persistence

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * DAO for draft schedule operations.
 * Draft schedules are editable until committed.
 */
@Dao
interface DraftScheduleDao {
    @Query("SELECT * FROM draft_schedules ORDER BY appName ASC")
    fun getAllDraftSchedules(): Flow<List<DraftScheduleEntity>>

    @Query("SELECT * FROM draft_schedules WHERE packageName = :packageName")
    suspend fun getDraftSchedule(packageName: String): DraftScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(schedule: DraftScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateAll(schedules: List<DraftScheduleEntity>)

    @Delete
    suspend fun delete(schedule: DraftScheduleEntity)

    @Query("DELETE FROM draft_schedules WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("DELETE FROM draft_schedules")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM draft_schedules")
    suspend fun count(): Int
}

/**
 * DAO for committed schedule operations.
 * Committed schedules are read-only during the commitment period.
 */
@Dao
interface CommittedScheduleDao {
    @Query("SELECT * FROM committed_schedules ORDER BY appName ASC")
    fun getAllCommittedSchedules(): Flow<List<CommittedScheduleEntity>>

    @Query("SELECT * FROM committed_schedules")
    suspend fun getAllCommittedSchedulesList(): List<CommittedScheduleEntity>

    @Query("SELECT * FROM committed_schedules WHERE packageName = :packageName")
    suspend fun getCommittedSchedule(packageName: String): CommittedScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<CommittedScheduleEntity>)

    @Query("DELETE FROM committed_schedules")
    suspend fun deleteAll()
}

/**
 * DAO for commitment state operations.
 */
@Dao
interface CommitmentStateDao {
    @Query("SELECT * FROM commitment_state WHERE id = 1")
    fun getCommitmentState(): Flow<CommitmentStateEntity?>

    @Query("SELECT * FROM commitment_state WHERE id = 1")
    suspend fun getCommitmentStateOnce(): CommitmentStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(state: CommitmentStateEntity)

    @Query("DELETE FROM commitment_state")
    suspend fun clear()
}
