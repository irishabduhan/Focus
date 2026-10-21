package com.aegis.app

import android.app.Application
import com.aegis.app.data.apps.AppListProvider
import com.aegis.app.data.persistence.AegisDatabase
import com.aegis.app.data.repository.ScheduleRepository
import com.aegis.app.domain.engine.ScheduleEvaluator
import com.aegis.app.enforcement.PermissionManager

/**
 * Application class for Aegis.
 * Provides singleton access to core dependencies.
 */
class AegisApplication : Application() {

    lateinit var database: AegisDatabase
        private set

    lateinit var scheduleRepository: ScheduleRepository
        private set

    lateinit var appListProvider: AppListProvider
        private set

    lateinit var permissionManager: PermissionManager
        private set

    lateinit var authRepository: com.aegis.app.data.repository.AuthRepository
        private set

    lateinit var approverRepository: com.aegis.app.data.repository.ApproverRepository
        private set

    lateinit var unlockRequestRepository: com.aegis.app.data.repository.UnlockRequestRepository
        private set

    val scheduleEvaluator = ScheduleEvaluator()
    val accessCycleEngine = com.aegis.app.domain.engine.AccessCycleEngine()

    override fun onCreate() {
        super.onCreate()

        database = AegisDatabase.getInstance(this)

        scheduleRepository = ScheduleRepository(
            draftScheduleDao = database.draftScheduleDao(),
            committedScheduleDao = database.committedScheduleDao(),
            commitmentStateDao = database.commitmentStateDao(),
            temporaryAuthorizationDao = database.temporaryAuthorizationDao(),
            accessCycleDao = database.accessCycleDao()
        )

        authRepository = com.aegis.app.data.repository.AuthRepository()
        approverRepository = com.aegis.app.data.repository.ApproverRepository()
        unlockRequestRepository = com.aegis.app.data.repository.UnlockRequestRepository(
            scheduleRepository = scheduleRepository
        )

        appListProvider = AppListProvider(this)
        permissionManager = PermissionManager(this)
    }
}
