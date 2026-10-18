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
        const val CHANNEL_ID = "aegis_enforcement"
        const val NOTIFICATION_ID = 1001
        const val CHECK_INTERVAL_MS = 1500L // Check every 1.5 seconds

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
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        startEnforcement()
        return START_STICKY // Restart if killed
    }

    override fun onDestroy() {
        enforcementJob?.cancel()
        super.onDestroy()
    }

    private fun startEnforcement() {
        enforcementJob?.cancel()
        enforcementJob = lifecycleScope.launch(Dispatchers.Default) {
            while (isActive) {
                try {
                    performEnforcementCheck()
                } catch (e: Exception) {
                    // Log but don't crash the service
                    e.printStackTrace()
                }
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    private suspend fun performEnforcementCheck() {
        val app = application as? AegisApplication ?: return
        val repository = app.scheduleRepository

        // Get current commitment state
        val commitment = repository.getCommitmentStateOnce()
        if (!commitment.isActive) {
            updateNotification("No active commitment")
            return
        }

        val currentTime = System.currentTimeMillis()
        val currentElapsed = SystemClock.elapsedRealtime()

        // Check if commitment has expired
        if (commitment.hasExpired(currentTime, currentElapsed)) {
            try {
                repository.clearExpiredCommitment(currentTime, currentElapsed)
                updateNotification("Commitment expired - schedules unlocked")
                return
            } catch (_: Exception) {
                // Commitment hasn't actually expired
            }
        }

        // Update last validated time
        repository.updateLastValidatedTime(currentElapsed)

        // Check foreground app
        val foregroundPackage = foregroundDetector.getForegroundPackage() ?: return

        // Don't block ourselves or the blocking screen
        if (foregroundPackage == packageName) return

        val now = LocalDateTime.now()
        val result = scheduleEvaluator.isAppAllowed(
            foregroundPackage,
            now,
            commitment.committedSchedules
        )

        when (result) {
            is AccessResult.Blocked -> {
                // Show blocking screen
                showBlockingScreen(result, foregroundPackage)
                updateNotification("Blocking ${result.appName}")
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
        }
        startActivity(intent)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Aegis Enforcement",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Monitors app usage to enforce your committed schedule"
            setShowBadge(false)
        }

        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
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
