package com.aegis.app.data.repository

import com.aegis.app.data.persistence.*
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CommitmentState
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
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
    private val commitmentStateDao: CommitmentStateDao,
    private val temporaryAuthorizationDao: TemporaryAuthorizationDao? = null,
    private val accessCycleDao: AccessCycleDao? = null
) {
    private val converters = ScheduleConverters()
    private val gson = Gson()

    // ─── Draft Schedules ───

    fun getDraftSchedules(): Flow<List<AppSchedule>> {
        return draftScheduleDao.getAllDraftSchedules().map { entities ->
            entities.map { converters.draftEntityToSchedule(it) }
        }
    }

    suspend fun getDraftSchedulesList(): List<AppSchedule> {
        return draftScheduleDao.getAllDraftSchedulesList().map {
            converters.draftEntityToSchedule(it)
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

    // ─── Temporary Authorization (Dual Approver Unlock) ───

    fun getTemporaryAuthorization(): Flow<com.aegis.app.domain.model.TemporaryAuthorization?> {
        val dao = temporaryAuthorizationDao ?: return kotlinx.coroutines.flow.flowOf(null)
        return dao.getAuthorization().map { entity ->
            entity?.let { toTemporaryAuthorization(it) }
        }
    }

    suspend fun getTemporaryAuthorizationOnce(): com.aegis.app.domain.model.TemporaryAuthorization? {
        val entity = temporaryAuthorizationDao?.getAuthorizationOnce() ?: return null
        return toTemporaryAuthorization(entity)
    }

    suspend fun saveTemporaryAuthorization(auth: com.aegis.app.domain.model.TemporaryAuthorization) {
        val dao = temporaryAuthorizationDao ?: return
        val entity = TemporaryAuthorizationEntity(
            id = 1,
            authorizationId = auth.authorizationId,
            requestId = auth.requestId,
            ownerUid = auth.ownerUid,
            allowedPackagesJson = gson.toJson(auth.allowedPackages),
            activatedAtMillis = auth.activatedAtMillis,
            expiresAtMillis = auth.expiresAtMillis,
            activationElapsedRealtime = auth.activationElapsedRealtime,
            durationSeconds = auth.durationSeconds
        )
        dao.insertOrUpdate(entity)
    }

    suspend fun clearTemporaryAuthorization() {
        temporaryAuthorizationDao?.clear()
    }

    private fun toTemporaryAuthorization(entity: TemporaryAuthorizationEntity): com.aegis.app.domain.model.TemporaryAuthorization {
        val pkgType = object : TypeToken<Set<String>>() {}.type
        val packages: Set<String> = runCatching {
            gson.fromJson<Set<String>>(entity.allowedPackagesJson, pkgType)
        }.getOrNull() ?: emptySet()

        return com.aegis.app.domain.model.TemporaryAuthorization(
            authorizationId = entity.authorizationId,
            requestId = entity.requestId,
            ownerUid = entity.ownerUid,
            allowedPackages = packages,
            activatedAtMillis = entity.activatedAtMillis,
            expiresAtMillis = entity.expiresAtMillis,
            activationElapsedRealtime = entity.activationElapsedRealtime,
            durationSeconds = entity.durationSeconds
        )
    }

    // ─── 5-Minute Access Cycles ───

    fun getAllAccessCycles(): Flow<List<com.aegis.app.domain.model.AppAccessCycle>> {
        val dao = accessCycleDao ?: return kotlinx.coroutines.flow.flowOf(emptyList())
        return dao.getAllAccessCycles().map { list ->
            list.map { converters.cycleEntityToModel(it) }
        }
    }

    fun getAllAccessCyclesMap(): Flow<Map<String, com.aegis.app.domain.model.AppAccessCycle>> {
        return getAllAccessCycles().map { list ->
            list.associateBy { it.packageName }
        }
    }

    fun getAccessCycleFlow(packageName: String): Flow<com.aegis.app.domain.model.AppAccessCycle?> {
        val dao = accessCycleDao ?: return kotlinx.coroutines.flow.flowOf(null)
        return dao.getAccessCycleFlow(packageName).map { entity ->
            entity?.let { converters.cycleEntityToModel(it) }
        }
    }

    suspend fun getAccessCycle(packageName: String): com.aegis.app.domain.model.AppAccessCycle? {
        val entity = accessCycleDao?.getAccessCycle(packageName) ?: return null
        return converters.cycleEntityToModel(entity)
    }

    suspend fun getAccessCyclesMapOnce(): Map<String, com.aegis.app.domain.model.AppAccessCycle> {
        val list = accessCycleDao?.getAllAccessCyclesList() ?: return emptyMap()
        return list.map { converters.cycleEntityToModel(it) }.associateBy { it.packageName }
    }

    suspend fun saveAccessCycle(cycle: com.aegis.app.domain.model.AppAccessCycle) {
        val dao = accessCycleDao ?: return
        dao.insertOrUpdate(converters.cycleModelToEntity(cycle))
    }

    suspend fun setAccessCycleEnabled(packageName: String, isEnabled: Boolean) {
        val existing = getAccessCycle(packageName)
        val cycle = if (existing != null) {
            existing.copy(
                isEnabled = isEnabled,
                currentState = if (isEnabled) {
                    if (existing.currentState == com.aegis.app.domain.model.CycleAccessState.DISABLED) {
                        com.aegis.app.domain.model.CycleAccessState.LOCKED_IDLE
                    } else existing.currentState
                } else com.aegis.app.domain.model.CycleAccessState.DISABLED
            )
        } else {
            if (isEnabled) {
                com.aegis.app.domain.model.AppAccessCycle.createEnabled(packageName)
            } else {
                com.aegis.app.domain.model.AppAccessCycle.createDefault(packageName)
            }
        }
        saveAccessCycle(cycle)
    }

    suspend fun setAccessCycleDuration(packageName: String, durationMinutes: Int) {
        val validMinutes = durationMinutes.coerceIn(
            com.aegis.app.domain.model.AppAccessCycle.MIN_DURATION_MINUTES,
            com.aegis.app.domain.model.AppAccessCycle.MAX_DURATION_MINUTES
        )
        val existing = getAccessCycle(packageName)
        val cycle = if (existing != null) {
            // Updating cycle duration applies to next cycle without modifying active deadlines
            existing.copy(
                cycleDurationMinutes = validMinutes,
                durationSeconds = validMinutes * 60L
            )
        } else {
            com.aegis.app.domain.model.AppAccessCycle.createDefault(packageName).copy(
                cycleDurationMinutes = validMinutes,
                durationSeconds = validMinutes * 60L
            )
        }
        saveAccessCycle(cycle)
    }

    suspend fun deleteAccessCycle(packageName: String) {
        accessCycleDao?.delete(packageName)
    }
}
