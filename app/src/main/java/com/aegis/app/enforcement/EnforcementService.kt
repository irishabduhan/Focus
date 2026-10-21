package com.aegis.app.enforcement

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.aegis.app.AegisApplication
import com.aegis.app.R
import com.aegis.app.domain.engine.AccessResult
import com.aegis.app.domain.engine.ScheduleEvaluator
import com.aegis.app.domain.model.CommitmentState
import com.aegis.app.ui.MainActivity
import com.aegis.app.ui.blocking.BlockingActivity
import kotlinx.coroutines.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

import android.util.Log

/**
 * Foreground service that enforces app restrictions.
 *
 * Monitors the foreground app and triggers the blocking screen when a restricted
 * app is used outside its allowed time window.
 *
 * Uses a periodic check approach with configurable intervals rather than
 * an always-polling tight loop.
 */
class EnforcementService : LifecycleService() {

    companion object {
        private const val TAG = "AegisEnforcement"
        const val CHANNEL_ID = "aegis_enforcement"
        const val CHANNEL_CYCLE_ALERTS = "aegis_cycle_alerts"
        const val NOTIFICATION_ID = 1001
        const val CHECK_INTERVAL_MS = 1000L // Check every 1 second for responsive enforcement

        fun start(context: Context) {
            val intent = Intent(context, EnforcementService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, EnforcementService::class.java)
            context.stopService(intent)
        }
    }

    private lateinit var foregroundDetector: ForegroundAppDetector
    private val scheduleEvaluator = ScheduleEvaluator()
    private var enforcementJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        foregroundDetector = ForegroundAppDetector(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification("Aegis protection active"))
        Log.d(TAG, "EnforcementService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        startEnforcement()
        Log.d(TAG, "EnforcementService started")
        return START_STICKY // Restart if killed
    }

    override fun onDestroy() {
        enforcementJob?.cancel()
        Log.d(TAG, "EnforcementService destroyed")
        super.onDestroy()
    }

    private fun startEnforcement() {
        enforcementJob?.cancel()
        enforcementJob = lifecycleScope.launch(Dispatchers.Default) {
            while (isActive) {
                try {
                    performEnforcementCheck()
                } catch (e: Exception) {
                    Log.e(TAG, "Error in enforcement check loop", e)
                }
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    private suspend fun performEnforcementCheck() {
        val app = application as? AegisApplication ?: return
        val repository = app.scheduleRepository

        val currentTime = System.currentTimeMillis()
        val currentElapsed = SystemClock.elapsedRealtime()

        // Get current commitment state
        val commitment = repository.getCommitmentStateOnce()
        val isCommitted = commitment.isActive

        if (isCommitted) {
            // Check if commitment has expired
            if (commitment.hasExpired(currentTime, currentElapsed)) {
                try {
                    repository.clearExpiredCommitment(currentTime, currentElapsed)
                    updateNotification("Commitment expired - schedules unlocked")
                    Log.i(TAG, "Commitment has expired and was cleared")
                    return
                } catch (_: Exception) {
                    // Commitment hasn't actually expired
                }
            }
            // Update last validated time
            repository.updateLastValidatedTime(currentElapsed)
        }

        val activeSchedules = if (isCommitted) {
            commitment.committedSchedules
        } else {
            repository.getDraftSchedulesList()
        }

        // Retrieve active 5-minute access cycles
        val accessCycles = repository.getAccessCyclesMapOnce().toMutableMap()

        val hasActiveCycles = accessCycles.values.any { it.isEnabled }
        if (activeSchedules.isEmpty() && !hasActiveCycles) {
            updateNotification(if (isCommitted) "No committed schedules" else "No active restrictions")
            return
        }

        // Retrieve active temporary unlock authorization (dual-approval grant)
        val tempAuth = repository.getTemporaryAuthorizationOnce()
        // If expired, clean up
        if (tempAuth != null && !tempAuth.isAppAuthorized("dummy", currentTime, currentElapsed) && tempAuth.remainingSeconds(currentTime, currentElapsed) <= 0) {
            repository.clearTemporaryAuthorization()
            Log.i(TAG, "Temporary authorization expired and cleared")
        }

        // Check foreground app
        val foregroundPackage = foregroundDetector.getForegroundPackage()
        val isAegisForeground = foregroundPackage == packageName
        Log.d(TAG, "Enforcement check: fgPkg=$foregroundPackage, isAegis=$isAegisForeground, isCommitted=$isCommitted, schedulesCount=${activeSchedules.size}")
        if (foregroundPackage == null) return

        // Process Block–Then–Allow Access Cycle for the foreground app
        val fgCycle = accessCycles[foregroundPackage]
        if (fgCycle != null && fgCycle.isEnabled) {
            val stepResult = app.accessCycleEngine.handleEnforcementStep(
                packageName = foregroundPackage,
                currentCycle = fgCycle,
                isForeground = true,
                isAegisForeground = isAegisForeground,
                currentTimeMillis = currentTime,
                currentElapsedRealtime = currentElapsed
            )
            if (stepResult.updatedCycle != null) {
                repository.saveAccessCycle(stepResult.updatedCycle)
                accessCycles[foregroundPackage] = stepResult.updatedCycle
                Log.d(TAG, "Access cycle updated for $foregroundPackage: state=${stepResult.updatedCycle.currentState}, action=${stepResult.action}")
            }
            if (stepResult.action == com.aegis.app.domain.engine.CycleAction.TRANSITION_TO_ALLOWED) {
                val appName = activeSchedules.find { it.packageName == foregroundPackage }?.appName ?: foregroundPackage
                val duration = stepResult.updatedCycle?.cycleDurationMinutes ?: fgCycle.cycleDurationMinutes
                notifyAppAllowed(foregroundPackage, appName, duration)
            }
        }

        // Process background access cycles (reset RELOCKED to LOCKED_IDLE when exited, or transition to allowed in background)
        for ((pkg, cycle) in accessCycles) {
            if (pkg != foregroundPackage && cycle.isEnabled) {
                val stepResult = app.accessCycleEngine.handleEnforcementStep(
                    packageName = pkg,
                    currentCycle = cycle,
                    isForeground = false,
                    isAegisForeground = isAegisForeground,
                    currentTimeMillis = currentTime,
                    currentElapsedRealtime = currentElapsed
                )
                if (stepResult.updatedCycle != null) {
                    repository.saveAccessCycle(stepResult.updatedCycle)
                    accessCycles[pkg] = stepResult.updatedCycle
                }
                if (stepResult.action == com.aegis.app.domain.engine.CycleAction.TRANSITION_TO_ALLOWED) {
                    val appName = activeSchedules.find { it.packageName == pkg }?.appName ?: pkg
                    val duration = stepResult.updatedCycle?.cycleDurationMinutes ?: cycle.cycleDurationMinutes
                    notifyAppAllowed(pkg, appName, duration)
                }
            }
        }

        // Don't block ourselves or the blocking screen
        if (foregroundPackage == packageName) return

        val now = LocalDateTime.now()
        val result = scheduleEvaluator.isAppAllowed(
            packageName = foregroundPackage,
            currentDateTime = now,
            committedSchedules = activeSchedules,
            temporaryAuthorization = tempAuth,
            accessCycle = accessCycles[foregroundPackage],
            currentTimeMillis = currentTime,
            currentElapsedRealtime = currentElapsed
        )

        Log.d(TAG, "Evaluation result for $foregroundPackage: $result")

        when (result) {
            is AccessResult.Blocked -> {
                // Show blocking screen
                Log.i(TAG, "Blocking application $foregroundPackage (${result.appName}). Reason: ${result.reason}")
                showBlockingScreen(result, foregroundPackage)
                updateNotification("Blocking ${result.appName}")
            }
            is AccessResult.CycleAccessAllowed -> {
                val min = result.remainingSeconds / 60
                val sec = result.remainingSeconds % 60
                updateNotification("${result.appName} 5-min cycle active (${String.format("%02d:%02d", min, sec)} left)")
            }
            is AccessResult.TemporarilyUnlocked -> {
                val minLeft = (result.remainingSeconds / 60) + 1
                updateNotification("${result.appName} temporarily unlocked (~$minLeft min left)")
            }
            is AccessResult.Allowed -> {
                updateNotification("${result.appName} allowed until ${result.windowEndsAt}")
            }
            is AccessResult.NotRestricted -> {
                // App not in restriction list - do nothing
            }
        }
    }

    private fun showBlockingScreen(result: AccessResult.Blocked, packageName: String) {
        val app = application as? AegisApplication
        val cycle = app?.scheduleRepository?.let {
            kotlinx.coroutines.runBlocking { it.getAccessCycle(packageName) }
        }

        val intent = Intent(this, BlockingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(BlockingActivity.EXTRA_APP_NAME, result.appName)
            putExtra(BlockingActivity.EXTRA_PACKAGE_NAME, packageName)
            putExtra(BlockingActivity.EXTRA_REASON, result.reason)
            putExtra(
                BlockingActivity.EXTRA_NEXT_ALLOWED,
                result.nextAllowedTime?.format(DateTimeFormatter.ofPattern("EEE, MMM d 'at' h:mm a"))
                    ?: "No upcoming window"
            )
            putExtra(BlockingActivity.EXTRA_BLOCKED_DEADLINE, cycle?.blockedDeadlineMillis ?: 0L)
            putExtra(BlockingActivity.EXTRA_ALLOWED_DEADLINE, cycle?.allowedDeadlineMillis ?: 0L)
            putExtra(BlockingActivity.EXTRA_CYCLE_DURATION, cycle?.cycleDurationMinutes ?: 5)
            putExtra(BlockingActivity.EXTRA_CYCLE_STATE, cycle?.currentState?.name ?: "")
        }
        startActivity(intent)
    }

    private fun notifyAppAllowed(targetPackage: String, appName: String, durationMinutes: Int) {
        val trampolineIntent = Intent(this, com.aegis.app.ui.blocking.CycleAppLaunchActivity::class.java).apply {
            putExtra(com.aegis.app.ui.blocking.CycleAppLaunchActivity.EXTRA_PACKAGE_NAME, targetPackage)
            putExtra(com.aegis.app.ui.blocking.CycleAppLaunchActivity.EXTRA_APP_NAME, appName)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            targetPackage.hashCode(),
            trampolineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_CYCLE_ALERTS)
            .setContentTitle("$appName is now available")
            .setContentText("$appName is available for $durationMinutes minutes.")
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(targetPackage.hashCode(), notification)
            Log.i(TAG, "Sent access available notification for $targetPackage ($durationMinutes min)")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to deliver notification (permission may be denied)", e)
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Aegis Enforcement",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Monitors app usage to enforce your committed schedule"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)

        val cycleAlertsChannel = NotificationChannel(
            CHANNEL_CYCLE_ALERTS,
            "App Access Cycle Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when restricted apps become available in Block–Then–Allow cycle"
            enableVibration(true)
        }
        manager.createNotificationChannel(cycleAlertsChannel)
    }

    private fun createNotification(text: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Aegis Protection")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, createNotification(text))
    }
}
