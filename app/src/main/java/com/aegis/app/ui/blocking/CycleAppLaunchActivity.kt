package com.aegis.app.ui.blocking

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import com.aegis.app.AegisApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Trampoline activity for handling notification clicks for Block–Then–Allow cycles.
 *
 * Verifies that the app's allowed phase is genuinely still active before launching
 * the requested application. If access has already expired, tapping the notification
 * will NOT grant access and will instead direct to the blocking screen.
 */
class CycleAppLaunchActivity : Activity() {

    companion object {
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val EXTRA_APP_NAME = "app_name"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val targetPackage = intent.getStringExtra(EXTRA_PACKAGE_NAME)
        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: targetPackage ?: "App"

        if (targetPackage.isNullOrBlank()) {
            finish()
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            val app = application as? AegisApplication
            if (app == null) {
                withContext(Dispatchers.Main) { finish() }
                return@launch
            }

            val currentTime = System.currentTimeMillis()
            val currentElapsed = SystemClock.elapsedRealtime()

            val cycle = app.scheduleRepository.getAccessCycle(targetPackage)
            val isAuthorized = cycle != null &&
                    cycle.isEnabled &&
                    cycle.isAllowedPhaseActive(currentTime, currentElapsed)

            withContext(Dispatchers.Main) {
                if (isAuthorized) {
                    val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(launchIntent)
                    } else {
                        Toast.makeText(this@CycleAppLaunchActivity, "Unable to open $appName", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    // Access expired or invalid - fail closed and show blocking screen
                    Toast.makeText(this@CycleAppLaunchActivity, "Access window for $appName has expired", Toast.LENGTH_LONG).show()
                    val blockIntent = Intent(this@CycleAppLaunchActivity, BlockingActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(BlockingActivity.EXTRA_APP_NAME, appName)
                        putExtra(BlockingActivity.EXTRA_PACKAGE_NAME, targetPackage)
                        putExtra(BlockingActivity.EXTRA_REASON, "Allowed phase has expired. Access is relocked.")
                        putExtra(BlockingActivity.EXTRA_NEXT_ALLOWED, "Open app to start a new cycle")
                    }
                    startActivity(blockIntent)
                }
                finish()
            }
        }
    }
}
