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

    val scheduleEvaluator = ScheduleEvaluator()

    override fun onCreate() {
        super.onCreate()

        database = AegisDatabase.getInstance(this)

        scheduleRepository = ScheduleRepository(
            draftScheduleDao = database.draftScheduleDao(),
            committedScheduleDao = database.committedScheduleDao(),
            commitmentStateDao = database.commitmentStateDao()
        )

        appListProvider = AppListProvider(this)
        permissionManager = PermissionManager(this)
    }
}
