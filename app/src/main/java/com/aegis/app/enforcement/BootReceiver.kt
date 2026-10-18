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
                    val commitment = app.scheduleRepository.getCommitmentStateOnce()

                    if (commitment.isActive) {
                        val currentTime = System.currentTimeMillis()
                        val currentElapsed = SystemClock.elapsedRealtime()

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
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
