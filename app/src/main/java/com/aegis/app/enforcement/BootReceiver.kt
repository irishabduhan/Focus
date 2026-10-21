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
 * Receives BOOT_COMPLETED and MY_PACKAGE_REPLACED broadcasts
 * to restart enforcement after device reboot or app update.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val app = context.applicationContext as? AegisApplication ?: return@launch
                    val currentTime = System.currentTimeMillis()
                    val currentElapsed = SystemClock.elapsedRealtime()

                    // Re-evaluate 5-minute access cycles to ensure reboot does not grant unintended access
                    val cycles = app.scheduleRepository.getAccessCyclesMapOnce()
                    var hasEnabledCycle = false
                    for ((_, cycle) in cycles) {
                        if (cycle.isEnabled) {
                            hasEnabledCycle = true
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

                    val commitment = app.scheduleRepository.getCommitmentStateOnce()
                    val hasDraftSchedules = app.scheduleRepository.getDraftSchedulesList().isNotEmpty()

                    if (commitment.isActive) {
                        if (!commitment.hasExpired(currentTime, currentElapsed)) {
                            // Restart enforcement service
                            EnforcementService.start(context)
                        } else {
                            // Commitment has expired - clear it
                            try {
                                app.scheduleRepository.clearExpiredCommitment(
                                    currentTime, currentElapsed
                                )
                            } catch (_: Exception) {}

                            if (hasEnabledCycle || hasDraftSchedules) {
                                EnforcementService.start(context)
                            }
                        }
                    } else if (hasEnabledCycle || hasDraftSchedules) {
                        EnforcementService.start(context)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
