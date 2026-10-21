package com.aegis.app.ui.blocking

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegis.app.AegisApplication
import com.aegis.app.domain.model.AppAccessCycle
import com.aegis.app.domain.model.CycleAccessState
import com.aegis.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen blocking activity shown when a restricted app is launched.
 *
 * For Block–Then–Allow cycles:
 * - Phase A (BLOCKED): Displays countdown showing remaining blocked time.
 * - Phase B (ALLOWED): Transforms to allow opening the restricted app directly
 *   from this screen, while verifying active authorization.
 * - After Phase B: Reverts to relocked state and removes launch action.
 */
class BlockingActivity : ComponentActivity() {

    companion object {
        const val EXTRA_APP_NAME = "app_name"
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val EXTRA_REASON = "reason"
        const val EXTRA_NEXT_ALLOWED = "next_allowed"
        const val EXTRA_BLOCKED_DEADLINE = "blocked_deadline"
        const val EXTRA_ALLOWED_DEADLINE = "allowed_deadline"
        const val EXTRA_CYCLE_DURATION = "cycle_duration"
        const val EXTRA_CYCLE_STATE = "cycle_state"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appName = intent.getStringExtra(EXTRA_APP_NAME) ?: "Unknown App"
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        val initialReason = intent.getStringExtra(EXTRA_REASON) ?: "Access restricted"
        val initialNextAllowed = intent.getStringExtra(EXTRA_NEXT_ALLOWED) ?: "Not scheduled"
        val blockedDeadline = intent.getLongExtra(EXTRA_BLOCKED_DEADLINE, 0L)
        val allowedDeadline = intent.getLongExtra(EXTRA_ALLOWED_DEADLINE, 0L)
        val cycleDuration = intent.getIntExtra(EXTRA_CYCLE_DURATION, 5)

        setContent {
            AegisTheme {
                BlockingScreen(
                    appName = appName,
                    packageName = packageName,
                    initialReason = initialReason,
                    initialNextAllowed = initialNextAllowed,
                    initialBlockedDeadline = blockedDeadline,
                    initialAllowedDeadline = allowedDeadline,
                    cycleDurationMinutes = cycleDuration,
                    onGoBack = { goToHomeScreen() },
                    onOpenApp = { targetPkg ->
                        launchRestrictedAppIfAuthorized(targetPkg, appName)
                    }
                )
            }
        }
    }

    private fun launchRestrictedAppIfAuthorized(targetPackage: String, appName: String) {
        val app = application as? AegisApplication ?: return
        val currentTime = System.currentTimeMillis()
        val currentElapsed = SystemClock.elapsedRealtime()

        val cycle = kotlinx.coroutines.runBlocking {
            app.scheduleRepository.getAccessCycle(targetPackage)
        }

        if (cycle != null && cycle.isEnabled && cycle.isAllowedPhaseActive(currentTime, currentElapsed)) {
            val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launchIntent)
                finishAndRemoveTask()
            } else {
                Toast.makeText(this, "Could not open $appName", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Access window for $appName has expired", Toast.LENGTH_SHORT).show()
        }
    }

    private fun goToHomeScreen() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finishAndRemoveTask()
    }

    @Deprecated("Use onBackPressedDispatcher")
    override fun onBackPressed() {
        goToHomeScreen()
    }
}

@Composable
fun BlockingScreen(
    appName: String,
    packageName: String,
    initialReason: String,
    initialNextAllowed: String,
    initialBlockedDeadline: Long,
    initialAllowedDeadline: Long,
    cycleDurationMinutes: Int,
    onGoBack: () -> Unit,
    onOpenApp: (String) -> Unit
) {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var currentElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var currentCycleState by remember { mutableStateOf<CycleAccessState?>(null) }
    var blockedDeadline by remember { mutableLongStateOf(initialBlockedDeadline) }
    var allowedDeadline by remember { mutableLongStateOf(initialAllowedDeadline) }

    // Coroutine ticker to update time and state dynamically
    LaunchedEffect(packageName) {
        while (true) {
            currentTime = System.currentTimeMillis()
            currentElapsed = SystemClock.elapsedRealtime()
            delay(1000)
        }
    }

    // Determine current phase based on deadlines
    val isCycleBlock = blockedDeadline > 0L || allowedDeadline > 0L
    val isBlockedPhase = isCycleBlock && currentTime < blockedDeadline
    val isAllowedPhase = isCycleBlock && currentTime >= blockedDeadline && currentTime < allowedDeadline
    val isRelockedPhase = isCycleBlock && currentTime >= allowedDeadline

    val blockedRemainingSec = if (isBlockedPhase) ((blockedDeadline - currentTime) / 1000L).coerceAtLeast(0L) else 0L
    val allowedRemainingSec = if (isAllowedPhase) ((allowedDeadline - currentTime) / 1000L).coerceAtLeast(0L) else 0L

    val accentColor = when {
        isAllowedPhase -> AllowedGreen
        isBlockedPhase -> BlockedRed
        else -> BlockedRed
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    if (isAllowedPhase) {
                        listOf(DarkBackground, Color(0xFF0A2E1A))
                    } else {
                        listOf(DarkBackground, Color(0xFF1A0A2E))
                    }
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(accentColor.copy(alpha = 0.3f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isAllowedPhase) Icons.Filled.LockOpen else Icons.Filled.Shield,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = when {
                    isAllowedPhase -> "Access Available!"
                    isBlockedPhase -> "Access Blocked"
                    else -> "Access Restricted"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = appName,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))

            // Info card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Reason / Phase header
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isAllowedPhase) Icons.Filled.CheckCircle else Icons.Filled.Block,
                            contentDescription = null,
                            tint = accentColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isAllowedPhase -> "Phase B: Temporarily Allowed ($cycleDurationMinutes min)"
                                isBlockedPhase -> "Phase A: Blocked ($cycleDurationMinutes min wait)"
                                isRelockedPhase -> "Allowed phase expired. Relocked."
                                else -> initialReason
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = DarkSurfaceVariant)
                    Spacer(Modifier.height(16.dp))

                    // Dynamic countdown / next available display
                    if (isBlockedPhase) {
                        Text(
                            text = "Remaining Wait Time",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextDisabled
                        )
                        Spacer(Modifier.height(4.dp))
                        val min = blockedRemainingSec / 60
                        val sec = blockedRemainingSec % 60
                        Text(
                            text = String.format("%02d:%02d", min, sec),
                            style = MaterialTheme.typography.headlineMedium,
                            color = BlockedRed,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Available for $cycleDurationMinutes min when timer completes",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    } else if (isAllowedPhase) {
                        Text(
                            text = "Remaining Allowed Time",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextDisabled
                        )
                        Spacer(Modifier.height(4.dp))
                        val min = allowedRemainingSec / 60
                        val sec = allowedRemainingSec % 60
                        Text(
                            text = String.format("%02d:%02d", min, sec),
                            style = MaterialTheme.typography.headlineMedium,
                            color = AllowedGreen,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "App will relock automatically when timer expires",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "Next Available",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextDisabled
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isRelockedPhase) "Launch app to start a new cycle" else initialNextAllowed,
                            style = MaterialTheme.typography.titleMedium,
                            color = AllowedGreen,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            // Action Button: If in Phase B (Allowed), show working "Open App" button!
            if (isAllowedPhase) {
                Button(
                    onClick = { onOpenApp(packageName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AllowedGreen
                    )
                ) {
                    Icon(Icons.Filled.Launch, null, Modifier.size(20.dp), tint = Color.Black)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Open $appName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }

                Spacer(Modifier.height(12.dp))
            }

            // Go to Home button
            Button(
                onClick = onGoBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAllowedPhase) DarkSurfaceElevated else AegisPurple
                )
            ) {
                Icon(Icons.Filled.Home, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Go to Home",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                "Protected by Aegis Block–Then–Allow Enforcement",
                style = MaterialTheme.typography.labelSmall,
                color = TextDisabled
            )
        }
    }
}
