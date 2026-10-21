package com.aegis.app.enforcement

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.aegis.app.AegisApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives TIME_SET and TIMEZONE_CHANGED broadcasts.
 * Validates the commitment state when the system time changes
 * to prevent clock manipulation from bypassing the commitment.
 */
class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_TIME_CHANGED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? AegisApplication ?: return@launch
                    val commitment = app.scheduleRepository.getCommitmentStateOnce()

                    if (commitment.isActive) {
                        // Re-validate commitment with current time
                        val currentTime = System.currentTimeMillis()
                        val currentElapsed = SystemClock.elapsedRealtime()

                        if (commitment.hasExpired(currentTime, currentElapsed)) {
                            try {
                                app.scheduleRepository.clearExpiredCommitment(
                                    currentTime, currentElapsed
                                )
                            } catch (_: Exception) {}
                        }

                        // Update last validated time
                        app.scheduleRepository.updateLastValidatedTime(currentElapsed)
                    }

                    // Re-evaluate active access cycles to prevent clock manipulation from bypassing restriction
                    val currentTime = System.currentTimeMillis()
                    val currentElapsed = SystemClock.elapsedRealtime()
                    val cycles = app.scheduleRepository.getAccessCyclesMapOnce()
                    for ((_, cycle) in cycles) {
                        if (cycle.isEnabled) {
                            val reevaluated = app.accessCycleEngine.evaluateOnStartupOrReboot(
                                currentCycle = cycle,
                                currentTimeMillis = currentTime,
                                currentElapsedRealtime = currentElapsed
                            )
                            if (reevaluated != cycle) {
                                app.scheduleRepository.saveAccessCycle(reevaluated)
                            }
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
