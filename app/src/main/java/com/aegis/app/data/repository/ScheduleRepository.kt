package com.aegis.app.data.repository

import android.os.SystemClock
import com.aegis.app.data.persistence.*
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CommitmentState
import com.aegis.app.domain.model.RestrictionMode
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
            val schedules = schedulesEntities.map { converters.committedEntityToSchedule(it) }
            val hasActiveSchedules = schedules.isNotEmpty()
            if ((stateEntity == null || !stateEntity.isActive) && !hasActiveSchedules) {
                CommitmentState.EMPTY
            } else {
                val maxExpiry = schedules.map { it.expiryTimeMillis }.filter { it > 0 }.maxOrNull()
                    ?: stateEntity?.expiryTimeMillis ?: 0L
                val minActivation = schedules.map { it.activationTimeMillis }.filter { it > 0 }.minOrNull()
                    ?: stateEntity?.activationTimeMillis ?: 0L

                CommitmentState(
                    isActive = hasActiveSchedules || (stateEntity?.isActive == true),
                    committedSchedules = schedules,
                    activationTimeMillis = minActivation,
                    activationElapsedRealtime = stateEntity?.activationElapsedRealtime ?: 0L,
                    expiryTimeMillis = maxExpiry,
                    lastValidatedElapsedRealtime = stateEntity?.lastValidatedElapsedRealtime ?: 0L
                )
            }
        }
    }

    suspend fun getCommitmentStateOnce(): CommitmentState {
        val schedules = committedScheduleDao.getAllCommittedSchedulesList().map {
            converters.committedEntityToSchedule(it)
        }
        val stateEntity = commitmentStateDao.getCommitmentStateOnce()

        if ((stateEntity == null || !stateEntity.isActive) && schedules.isEmpty()) {
            return CommitmentState.EMPTY
        }

        val maxExpiry = schedules.map { it.expiryTimeMillis }.filter { it > 0 }.maxOrNull()
            ?: stateEntity?.expiryTimeMillis ?: 0L
        val minActivation = schedules.map { it.activationTimeMillis }.filter { it > 0 }.minOrNull()
            ?: stateEntity?.activationTimeMillis ?: 0L

        return CommitmentState(
            isActive = schedules.isNotEmpty() || (stateEntity?.isActive == true),
            committedSchedules = schedules,
            activationTimeMillis = minActivation,
            activationElapsedRealtime = stateEntity?.activationElapsedRealtime ?: 0L,
            expiryTimeMillis = maxExpiry,
            lastValidatedElapsedRealtime = stateEntity?.lastValidatedElapsedRealtime ?: 0L
        )
    }

    /**
     * Commits the given schedules. For each newly committed schedule, assigns independent
     * activation and expiry timestamps (default 7 days) if not already set.
     * Preserves existing committed apps and their start/expiry times.
     *
     * Multiple apps can be committed at different times. Adding apps does not reset
     * or modify existing app commitments, timers, restriction modes, or expiry dates.
     */
    suspend fun commitSchedules(
        schedules: List<AppSchedule>,
        currentTimeMillis: Long,
        currentElapsedRealtime: Long,
        commitmentDurationMs: Long = CommitmentState.COMMITMENT_DURATION_MS
    ) {
        val existingCommitted = committedScheduleDao.getAllCommittedSchedulesList()
            .map { converters.committedEntityToSchedule(it) }
            .associateBy { it.packageName }

        val toInsert = mutableListOf<CommittedScheduleEntity>()

        for (schedule in schedules) {
            val existing = existingCommitted[schedule.packageName]
            if (existing != null && existing.isCommitted(currentTimeMillis, currentElapsedRealtime)) {
                // Already committed and active. Preserve existing timestamps and restriction settings.
                continue
            }

            // Assign independent start and end times for newly committed app
            val activationTime = if (schedule.activationTimeMillis > 0) schedule.activationTimeMillis else currentTimeMillis
            val activationElapsed = if (schedule.activationElapsedRealtime > 0) schedule.activationElapsedRealtime else currentElapsedRealtime
            val expiryTime = if (schedule.expiryTimeMillis > 0) schedule.expiryTimeMillis else (activationTime + commitmentDurationMs)

            val newCommitted = schedule.copy(
                activationTimeMillis = activationTime,
                activationElapsedRealtime = activationElapsed,
                expiryTimeMillis = expiryTime,
                lastValidatedElapsedRealtime = currentElapsedRealtime
            )
            toInsert.add(converters.scheduleToCommittedEntity(newCommitted))
            // Remove from draft schedules once committed
            draftScheduleDao.deleteByPackage(schedule.packageName)
        }

        if (toInsert.isNotEmpty()) {
            committedScheduleDao.insertAll(toInsert)
        }

        // Re-read all committed schedules to compute overall active commitment state
        val allCommitted = committedScheduleDao.getAllCommittedSchedulesList()
            .map { converters.committedEntityToSchedule(it) }

        if (allCommitted.isNotEmpty()) {
            val earliestActivation = allCommitted.map { it.activationTimeMillis }.filter { it > 0 }.minOrNull() ?: currentTimeMillis
            val maxExpiry = allCommitted.map { it.expiryTimeMillis }.filter { it > 0 }.maxOrNull() ?: (currentTimeMillis + commitmentDurationMs)

            val stateEntity = CommitmentStateEntity(
                id = 1,
                isActive = true,
                activationTimeMillis = earliestActivation,
                activationElapsedRealtime = currentElapsedRealtime,
                expiryTimeMillis = maxExpiry,
                lastValidatedElapsedRealtime = currentElapsedRealtime
            )
            commitmentStateDao.insertOrUpdate(stateEntity)
        }
    }

    /**
     * Clears expired commitments.
     * Only removes apps whose individual commitment duration has elapsed.
     * When all committed apps have expired, marks the overall commitment inactive.
     */
    suspend fun clearExpiredCommitment(
        currentTimeMillis: Long,
        currentElapsedRealtime: Long
    ) {
        val committed = committedScheduleDao.getAllCommittedSchedulesList()
            .map { converters.committedEntityToSchedule(it) }

        val expired = committed.filter { it.hasExpired(currentTimeMillis, currentElapsedRealtime) }
        for (schedule in expired) {
            committedScheduleDao.deleteByPackage(schedule.packageName)
        }

        val remaining = committed.filter { !it.hasExpired(currentTimeMillis, currentElapsedRealtime) }
        if (remaining.isEmpty()) {
            commitmentStateDao.insertOrUpdate(
                CommitmentStateEntity(id = 1, isActive = false)
            )
        } else {
            val maxExpiry = remaining.map { it.expiryTimeMillis }.filter { it > 0 }.maxOrNull() ?: currentTimeMillis
            val existing = commitmentStateDao.getCommitmentStateOnce()
            if (existing != null) {
                commitmentStateDao.insertOrUpdate(
                    existing.copy(expiryTimeMillis = maxExpiry, lastValidatedElapsedRealtime = currentElapsedRealtime)
                )
            }
        }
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
                    if (existing.normalizedState() == com.aegis.app.domain.model.CycleAccessState.DISABLED) {
                        com.aegis.app.domain.model.CycleAccessState.READY_TO_USE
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

    suspend fun setRestrictionMode(packageName: String, mode: RestrictionMode) {
        val existing = getAccessCycle(packageName) ?: com.aegis.app.domain.model.AppAccessCycle.createDefault(packageName)
        if (existing.restrictionMode == mode) return

        val currentTime = System.currentTimeMillis()
        val currentElapsed = SystemClock.elapsedRealtime()

        // Safely handle active timers when switching modes to prevent accidental access:
        // 1. If currently in allowed window, cancel active access window to prevent bypass.
        // 2. If currently in wait/cooldown phase, keep app blocked in the new mode.
        val newAllowedMinutes = if (mode == RestrictionMode.MODE_A_BLOCK_FIRST) existing.modeAAllowMinutes else existing.modeBAllowMinutes
        val newBlockedMinutes = if (mode == RestrictionMode.MODE_A_BLOCK_FIRST) existing.modeABlockMinutes else existing.modeBBlockMinutes

        val isBlockActive = existing.isCooldownActive(currentTime, currentElapsed)
        val isAllowedActive = existing.isAllowedPhaseActive(currentTime, currentElapsed)

        val newState = when {
            isBlockActive -> {
                if (mode == RestrictionMode.MODE_A_BLOCK_FIRST) com.aegis.app.domain.model.CycleAccessState.BLOCKED_WAIT
                else com.aegis.app.domain.model.CycleAccessState.COOLDOWN
            }
            isAllowedActive -> {
                com.aegis.app.domain.model.CycleAccessState.READY_TO_USE
            }
            else -> com.aegis.app.domain.model.CycleAccessState.READY_TO_USE
        }

        val updatedCycle = existing.copy(
            restrictionMode = mode,
            currentState = newState,
            allowedDurationMinutes = newAllowedMinutes,
            blockedDurationMinutes = newBlockedMinutes,
            allowedStartMillis = if (isAllowedActive) 0L else existing.allowedStartMillis,
            allowedDeadlineMillis = if (isAllowedActive) 0L else existing.allowedDeadlineMillis,
            allowedStartElapsedRealtime = if (isAllowedActive) -1L else existing.allowedStartElapsedRealtime
        )
        saveAccessCycle(updatedCycle)
    }

    suspend fun setModeADurations(packageName: String, blockMinutes: Int, allowMinutes: Int) {
        val validBlock = blockMinutes.coerceIn(
            com.aegis.app.domain.model.AppAccessCycle.MIN_DURATION_MINUTES,
            com.aegis.app.domain.model.AppAccessCycle.MAX_DURATION_MINUTES
        )
        val validAllow = allowMinutes.coerceIn(
            com.aegis.app.domain.model.AppAccessCycle.MIN_DURATION_MINUTES,
            com.aegis.app.domain.model.AppAccessCycle.MAX_DURATION_MINUTES
        )
        val existing = getAccessCycle(packageName) ?: com.aegis.app.domain.model.AppAccessCycle.createDefault(packageName)
        val isModeA = existing.restrictionMode == RestrictionMode.MODE_A_BLOCK_FIRST
        val updated = existing.copy(
            modeABlockMinutes = validBlock,
            modeAAllowMinutes = validAllow,
            allowedDurationMinutes = if (isModeA) validAllow else existing.allowedDurationMinutes,
            blockedDurationMinutes = if (isModeA) validBlock else existing.blockedDurationMinutes,
            cycleDurationMinutes = if (isModeA) validAllow else existing.cycleDurationMinutes,
            durationSeconds = (if (isModeA) validAllow else existing.allowedDurationMinutes) * 60L
        )
        saveAccessCycle(updated)
    }

    suspend fun setModeBDurations(packageName: String, allowMinutes: Int, blockMinutes: Int) {
        val validAllow = allowMinutes.coerceIn(
            com.aegis.app.domain.model.AppAccessCycle.MIN_DURATION_MINUTES,
            com.aegis.app.domain.model.AppAccessCycle.MAX_DURATION_MINUTES
        )
        val validBlock = blockMinutes.coerceIn(
            com.aegis.app.domain.model.AppAccessCycle.MIN_DURATION_MINUTES,
            com.aegis.app.domain.model.AppAccessCycle.MAX_DURATION_MINUTES
        )
        val existing = getAccessCycle(packageName) ?: com.aegis.app.domain.model.AppAccessCycle.createDefault(packageName)
        val isModeB = existing.restrictionMode == RestrictionMode.MODE_B_USE_FIRST
        val updated = existing.copy(
            modeBAllowMinutes = validAllow,
            modeBBlockMinutes = validBlock,
            allowedDurationMinutes = if (isModeB) validAllow else existing.allowedDurationMinutes,
            blockedDurationMinutes = if (isModeB) validBlock else existing.blockedDurationMinutes,
            cycleDurationMinutes = if (isModeB) validAllow else existing.cycleDurationMinutes,
            durationSeconds = (if (isModeB) validAllow else existing.allowedDurationMinutes) * 60L
        )
        saveAccessCycle(updated)
    }

    suspend fun setAccessCycleDurations(packageName: String, allowedMinutes: Int, blockedMinutes: Int) {
        val validAllowed = allowedMinutes.coerceIn(
            com.aegis.app.domain.model.AppAccessCycle.MIN_DURATION_MINUTES,
            com.aegis.app.domain.model.AppAccessCycle.MAX_DURATION_MINUTES
        )
        val validBlocked = blockedMinutes.coerceIn(
            com.aegis.app.domain.model.AppAccessCycle.MIN_DURATION_MINUTES,
            com.aegis.app.domain.model.AppAccessCycle.MAX_DURATION_MINUTES
        )
        val existing = getAccessCycle(packageName)
        val cycle = if (existing != null) {
            val isModeA = existing.restrictionMode == RestrictionMode.MODE_A_BLOCK_FIRST
            existing.copy(
                allowedDurationMinutes = validAllowed,
                blockedDurationMinutes = validBlocked,
                modeABlockMinutes = if (isModeA) validBlocked else existing.modeABlockMinutes,
                modeAAllowMinutes = if (isModeA) validAllowed else existing.modeAAllowMinutes,
                modeBAllowMinutes = if (!isModeA) validAllowed else existing.modeBAllowMinutes,
                modeBBlockMinutes = if (!isModeA) validBlocked else existing.modeBBlockMinutes,
                cycleDurationMinutes = validAllowed,
                durationSeconds = validAllowed * 60L
            )
        } else {
            com.aegis.app.domain.model.AppAccessCycle.createDefault(packageName).copy(
                allowedDurationMinutes = validAllowed,
                blockedDurationMinutes = validBlocked,
                cycleDurationMinutes = validAllowed,
                durationSeconds = validAllowed * 60L
            )
        }
        saveAccessCycle(cycle)
    }

    suspend fun setAllowedDuration(packageName: String, allowedMinutes: Int) {
        val existing = getAccessCycle(packageName)
        val blocked = existing?.blockedDurationMinutes ?: com.aegis.app.domain.model.AppAccessCycle.DEFAULT_BLOCKED_DURATION_MINUTES
        setAccessCycleDurations(packageName, allowedMinutes, blocked)
    }

    suspend fun setBlockedDuration(packageName: String, blockedMinutes: Int) {
        val existing = getAccessCycle(packageName)
        val allowed = existing?.allowedDurationMinutes ?: com.aegis.app.domain.model.AppAccessCycle.DEFAULT_ALLOWED_DURATION_MINUTES
        setAccessCycleDurations(packageName, allowed, blockedMinutes)
    }

    suspend fun setAccessCycleDuration(packageName: String, durationMinutes: Int) {
        setAccessCycleDurations(packageName, durationMinutes, durationMinutes)
    }

    suspend fun deleteAccessCycle(packageName: String) {
        accessCycleDao?.delete(packageName)
    }
}
