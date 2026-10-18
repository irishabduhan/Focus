package com.aegis.app.data.repository

import com.aegis.app.data.persistence.*
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CommitmentState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Repository for managing schedules and commitment state.
 * Provides a clean API over the Room database.
 */
class ScheduleRepository(
    private val draftScheduleDao: DraftScheduleDao,
    private val committedScheduleDao: CommittedScheduleDao,
    private val commitmentStateDao: CommitmentStateDao
) {
    private val converters = ScheduleConverters()

    // ─── Draft Schedules ───

    fun getDraftSchedules(): Flow<List<AppSchedule>> {
        return draftScheduleDao.getAllDraftSchedules().map { entities ->
            entities.map { converters.draftEntityToSchedule(it) }
        }
    }

    suspend fun getDraftSchedule(packageName: String): AppSchedule? {
        return draftScheduleDao.getDraftSchedule(packageName)?.let {
            converters.draftEntityToSchedule(it)
        }
    }

    suspend fun saveDraftSchedule(schedule: AppSchedule) {
        draftScheduleDao.insertOrUpdate(converters.scheduleToDraftEntity(schedule))
    }

    suspend fun saveDraftSchedules(schedules: List<AppSchedule>) {
        draftScheduleDao.insertOrUpdateAll(schedules.map { converters.scheduleToDraftEntity(it) })
    }

    suspend fun removeDraftSchedule(packageName: String) {
        draftScheduleDao.deleteByPackage(packageName)
    }

    suspend fun clearDraftSchedules() {
        draftScheduleDao.deleteAll()
    }

    // ─── Committed Schedules ───

    fun getCommittedSchedules(): Flow<List<AppSchedule>> {
        return committedScheduleDao.getAllCommittedSchedules().map { entities ->
            entities.map { converters.committedEntityToSchedule(it) }
        }
    }

    suspend fun getCommittedSchedulesList(): List<AppSchedule> {
        return committedScheduleDao.getAllCommittedSchedulesList().map {
            converters.committedEntityToSchedule(it)
        }
    }

    suspend fun getCommittedSchedule(packageName: String): AppSchedule? {
        return committedScheduleDao.getCommittedSchedule(packageName)?.let {
            converters.committedEntityToSchedule(it)
        }
    }

    // ─── Commitment State ───

    fun getCommitmentState(): Flow<CommitmentState> {
        return combine(
            commitmentStateDao.getCommitmentState(),
            committedScheduleDao.getAllCommittedSchedules()
        ) { stateEntity, schedulesEntities ->
            if (stateEntity == null || !stateEntity.isActive) {
                CommitmentState.EMPTY
            } else {
                CommitmentState(
                    isActive = stateEntity.isActive,
                    committedSchedules = schedulesEntities.map {
                        converters.committedEntityToSchedule(it)
                    },
                    activationTimeMillis = stateEntity.activationTimeMillis,
                    activationElapsedRealtime = stateEntity.activationElapsedRealtime,
                    expiryTimeMillis = stateEntity.expiryTimeMillis,
                    lastValidatedElapsedRealtime = stateEntity.lastValidatedElapsedRealtime
                )
            }
        }
    }

    suspend fun getCommitmentStateOnce(): CommitmentState {
        val stateEntity = commitmentStateDao.getCommitmentStateOnce()
            ?: return CommitmentState.EMPTY
        if (!stateEntity.isActive) return CommitmentState.EMPTY

        val schedules = committedScheduleDao.getAllCommittedSchedulesList().map {
            converters.committedEntityToSchedule(it)
        }

        return CommitmentState(
            isActive = stateEntity.isActive,
            committedSchedules = schedules,
            activationTimeMillis = stateEntity.activationTimeMillis,
            activationElapsedRealtime = stateEntity.activationElapsedRealtime,
            expiryTimeMillis = stateEntity.expiryTimeMillis,
            lastValidatedElapsedRealtime = stateEntity.lastValidatedElapsedRealtime
        )
    }

    /**
     * Commits the given schedules. This creates an immutable snapshot.
     * Only callable when no active commitment exists.
     *
     * @throws IllegalStateException if a commitment is already active.
     */
    suspend fun commitSchedules(
        schedules: List<AppSchedule>,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ) {
        val existingState = commitmentStateDao.getCommitmentStateOnce()
        if (existingState?.isActive == true) {
            val remaining = CommitmentState(
                isActive = true,
                expiryTimeMillis = existingState.expiryTimeMillis,
                activationTimeMillis = existingState.activationTimeMillis,
                activationElapsedRealtime = existingState.activationElapsedRealtime,
                lastValidatedElapsedRealtime = existingState.lastValidatedElapsedRealtime
            ).remainingTimeMillis(currentTimeMillis, currentElapsedRealtime)

            if (remaining > 0) {
                throw IllegalStateException(
                    "Cannot commit: active commitment has ${remaining / 1000 / 60} minutes remaining"
                )
            }
        }

        // Store committed schedules
        committedScheduleDao.deleteAll()
        committedScheduleDao.insertAll(schedules.map { converters.scheduleToCommittedEntity(it) })

        // Store commitment state
        val newState = CommitmentStateEntity(
            id = 1,
            isActive = true,
            activationTimeMillis = currentTimeMillis,
            activationElapsedRealtime = currentElapsedRealtime,
            expiryTimeMillis = currentTimeMillis + CommitmentState.COMMITMENT_DURATION_MS,
            lastValidatedElapsedRealtime = currentElapsedRealtime
        )
        commitmentStateDao.insertOrUpdate(newState)
    }

    /**
     * Clears the commitment after it has expired.
     * Only callable when the commitment has actually expired.
     */
    suspend fun clearExpiredCommitment(
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ) {
        val state = getCommitmentStateOnce()
        if (state.isActive && !state.hasExpired(currentTimeMillis, currentElapsedRealtime)) {
            throw IllegalStateException("Cannot clear: commitment has not expired")
        }

        committedScheduleDao.deleteAll()
        commitmentStateDao.insertOrUpdate(
            CommitmentStateEntity(id = 1, isActive = false)
        )
    }

    /**
     * Updates the last validated elapsed realtime.
     * Used for monotonic time tracking across enforcement checks.
     */
    suspend fun updateLastValidatedTime(elapsedRealtime: Long) {
        val state = commitmentStateDao.getCommitmentStateOnce() ?: return
        commitmentStateDao.insertOrUpdate(
            state.copy(lastValidatedElapsedRealtime = elapsedRealtime)
        )
    }
}
