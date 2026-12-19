package com.aegis.app.ui.blocking

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegis.app.data.repository.MotivationalRepository
import com.aegis.app.domain.model.MotivationalWallpaper
import com.aegis.app.ui.theme.*
import kotlinx.coroutines.delay

/**
 * Full-screen blocking activity shown when a restricted app is launched or blocked.
 *
 * For On-Demand Access with Mandatory Cooldown:
 * - During COOLDOWN: Actively blocks the app and displays remaining mandatory cooldown time.
 *   Attempts during cooldown do not reset, shorten, or extend cooldown.
 * - When Cooldown Completes: Prompts user to launch the app from their home screen/launcher
 *   to start their permitted access window.
 * - Features motivational wallpapers/quotes that shuffle on each launch attempt to encourage avoiding restricted apps.
 */
class BlockingActivity : ComponentActivity() {

    companion object {
        const val EXTRA_APP_NAME = "app_name"
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val EXTRA_REASON = "reason"
        const val EXTRA_NEXT_ALLOWED = "next_allowed"
        const val EXTRA_BLOCKED_DEADLINE = "blocked_deadline"
        const val EXTRA_COOLDOWN_DEADLINE = "cooldown_deadline"
        const val EXTRA_ALLOWED_DEADLINE = "allowed_deadline"
        const val EXTRA_ALLOWED_DURATION = "allowed_duration"
        const val EXTRA_BLOCKED_DURATION = "blocked_duration"
        const val EXTRA_CYCLE_DURATION = "cycle_duration"
        const val EXTRA_CYCLE_STATE = "cycle_state"
        const val EXTRA_RESTRICTION_MODE = "restriction_mode"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        renderContent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        renderContent(intent)
    }

    private fun renderContent(sourceIntent: Intent) {
        val appName = sourceIntent.getStringExtra(EXTRA_APP_NAME) ?: "Unknown App"
        val packageName = sourceIntent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        val initialReason = sourceIntent.getStringExtra(EXTRA_REASON) ?: "Access restricted"
        val initialNextAllowed = sourceIntent.getStringExtra(EXTRA_NEXT_ALLOWED) ?: "Not scheduled"
        val cooldownDeadline = sourceIntent.getLongExtra(EXTRA_COOLDOWN_DEADLINE, 0L).takeIf { it > 0L }
            ?: sourceIntent.getLongExtra(EXTRA_BLOCKED_DEADLINE, 0L)
        val allowedDeadline = sourceIntent.getLongExtra(EXTRA_ALLOWED_DEADLINE, 0L)
        val allowedDuration = sourceIntent.getIntExtra(EXTRA_ALLOWED_DURATION, 5)
        val blockedDuration = sourceIntent.getIntExtra(EXTRA_BLOCKED_DURATION, 5)
        val cycleState = sourceIntent.getStringExtra(EXTRA_CYCLE_STATE) ?: ""
        val restrictionMode = sourceIntent.getStringExtra(EXTRA_RESTRICTION_MODE) ?: ""

        setContent {
            AegisTheme {
                BlockingScreen(
                    appName = appName,
                    packageName = packageName,
                    initialReason = initialReason,
                    initialNextAllowed = initialNextAllowed,
                    initialCooldownDeadline = cooldownDeadline,
                    initialAllowedDeadline = allowedDeadline,
                    allowedDurationMinutes = allowedDuration,
                    blockedDurationMinutes = blockedDuration,
                    cycleState = cycleState,
                    restrictionMode = restrictionMode,
                    onGoBack = { goToHomeScreen() }
                )
            }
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
    initialCooldownDeadline: Long,
    initialAllowedDeadline: Long,
    allowedDurationMinutes: Int,
    blockedDurationMinutes: Int,
    cycleState: String,
    restrictionMode: String = "",
    onGoBack: () -> Unit
) {
    val context = LocalContext.current
    val motivationalRepo = remember { MotivationalRepository(context) }
    val isWallpapersEnabled by motivationalRepo.isWallpapersEnabled.collectAsState()
    var currentWallpaper by remember { mutableStateOf(motivationalRepo.getRandomWallpaper()) }

    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Coroutine ticker to update time dynamically every second
    LaunchedEffect(packageName) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(1000)
        }
    }

    val isModeA = restrictionMode == "MODE_A_BLOCK_FIRST"
    val isCycleBlock = initialCooldownDeadline > 0L
    val isCooldownActive = isCycleBlock && currentTime < initialCooldownDeadline
    val isCooldownComplete = isCycleBlock && currentTime >= initialCooldownDeadline

    val cooldownRemainingSec = if (isCooldownActive) {
        ((initialCooldownDeadline - currentTime) / 1000L).coerceAtLeast(0L)
    } else 0L

    val accentColor = when {
        isCooldownComplete -> if (isModeA) AllowedGreen else WarningAmber
        isCooldownActive -> BlockedRed
        else -> BlockedRed
    }

    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (isWallpapersEnabled) Color(currentWallpaper.gradientColorStart).copy(alpha = 0.8f) else DarkBackground,
                        Color(0xFF0F081D)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(24.dp))

            // Icon
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(accentColor.copy(alpha = 0.35f), Color.Transparent)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isCooldownComplete -> if (isModeA) Icons.Filled.LockOpen else Icons.Filled.HourglassEmpty
                        else -> Icons.Filled.Shield
                    },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = when {
                    isCooldownComplete -> if (isModeA) "Access Available" else "Cooldown Complete"
                    isCooldownActive -> if (isModeA) "Wait Before Access" else "Cooldown Active"
                    else -> "Access Restricted"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = appName,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            // ─── Motivational Wallpaper Card (Shuffling Quote) ───
            if (isWallpapersEnabled) {
                MotivationalWallpaperBlockCard(
                    wallpaper = currentWallpaper,
                    onShuffle = {
                        currentWallpaper = motivationalRepo.getRandomWallpaper(currentWallpaper.id)
                    }
                )
                Spacer(Modifier.height(20.dp))
            }

            // ─── Info card ───
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.95f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Reason header
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when {
                                isCooldownComplete -> Icons.Filled.CheckCircle
                                else -> Icons.Filled.Block
                            },
                            contentDescription = null,
                            tint = accentColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                isCooldownComplete -> if (isModeA) "Access Window Ready" else "Ready for Next Launch Attempt"
                                isCooldownActive -> if (isModeA) "Mode A — Block First ($blockedDurationMinutes min wait)" else "Mandatory Cooldown ($blockedDurationMinutes min)"
                                else -> initialReason
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = DarkSurfaceVariant)
                    Spacer(Modifier.height(14.dp))

                    if (isCooldownActive) {
                        Text(
                            text = if (isModeA) "Remaining Wait Time" else "Remaining Cooldown Time",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextDisabled
                        )
                        Spacer(Modifier.height(4.dp))
                        val min = cooldownRemainingSec / 60
                        val sec = cooldownRemainingSec % 60
                        Text(
                            text = String.format("%02d:%02d", min, sec),
                            style = MaterialTheme.typography.headlineMedium,
                            color = BlockedRed,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isModeA) {
                                "Wait for the initial block period to finish. Access will be granted automatically for $allowedDurationMinutes minutes."
                            } else {
                                "App remains blocked. Retrying does not reset or extend cooldown."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    } else if (isCooldownComplete) {
                        Text(
                            text = if (isModeA) "Access Window Ready" else "Eligible to Open",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextDisabled
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isModeA) "Wait period completed" else "Cooldown has elapsed",
                            style = MaterialTheme.typography.titleMedium,
                            color = AllowedGreen,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isModeA) {
                                "Mode A has unlocked $appName for $allowedDurationMinutes minutes! Open it from your home screen."
                            } else {
                                "Open $appName from your home screen or app launcher to start your $allowedDurationMinutes min usage window."
                            },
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
                            text = initialNextAllowed,
                            style = MaterialTheme.typography.titleMedium,
                            color = AllowedGreen,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Go to Home button
            Button(
                onClick = onGoBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AegisPurple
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
                "Protected by Ekagra On-Demand Access Enforcement",
                style = MaterialTheme.typography.labelSmall,
                color = TextDisabled
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun MotivationalWallpaperBlockCard(
    wallpaper: MotivationalWallpaper,
    onShuffle: () -> Unit
) {
    val bgGradient = Brush.linearGradient(
        listOf(
            Color(wallpaper.gradientColorStart).copy(alpha = 0.9f),
            Color(wallpaper.gradientColorEnd).copy(alpha = 0.95f)
        )
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgGradient)
                .padding(20.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = wallpaper.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    IconButton(
                        onClick = onShuffle,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shuffle,
                            contentDescription = "Shuffle Quote",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Icon(
                    imageVector = Icons.Outlined.FormatQuote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(32.dp)
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "\"${wallpaper.quote}\"",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "— ${wallpaper.author}",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
