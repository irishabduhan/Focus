package com.aegis.app

import android.app.Application
import com.aegis.app.data.apps.AppListProvider
import com.aegis.app.data.persistence.AegisDatabase
import com.aegis.app.data.repository.ScheduleRepository
import com.aegis.app.domain.engine.ScheduleEvaluator
import com.aegis.app.enforcement.PermissionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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

    lateinit var motivationalRepository: com.aegis.app.data.repository.MotivationalRepository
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
        motivationalRepository = com.aegis.app.data.repository.MotivationalRepository(this)

        appListProvider = AppListProvider(this)
        permissionManager = PermissionManager(this)

        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                val currentTime = System.currentTimeMillis()
                val currentElapsed = android.os.SystemClock.elapsedRealtime()
                val cycles = scheduleRepository.getAccessCyclesMapOnce()
                for ((_, cycle) in cycles) {
                    if (cycle.isEnabled) {
                        val reevaluated = accessCycleEngine.evaluateOnStartupOrReboot(
                            currentCycle = cycle,
                            currentTimeMillis = currentTime,
                            currentElapsedRealtime = currentElapsed
                        )
                        if (reevaluated != cycle) {
                            scheduleRepository.saveAccessCycle(reevaluated)
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }
}
