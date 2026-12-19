package com.aegis.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aegis.app.enforcement.BatteryOptimizationStatus
import com.aegis.app.enforcement.PermissionManager
import com.aegis.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    permissionStatus: PermissionManager.PermissionStatus,
    permissionManager: PermissionManager,
    onNavigateBack: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onNavigateToMotivationalWallpapers: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Automatically recheck actual permissions when user returns to Ekagra from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        containerColor = DarkBackground
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp, top = 8.dp)
        ) {
            // ─── Permissions Section ───
            item {
                Text(
                    "Enforcement Permissions",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                PermissionCard(
                    title = "Usage Data Access",
                    description = "Required to detect which app is in the foreground. " +
                                "Without this, Ekagra cannot enforce restrictions.",
                    icon = Icons.Outlined.DataUsage,
                    isGranted = permissionStatus.usageStatsGranted,
                    isCritical = true,
                    onRequest = {
                        try {
                            context.startActivity(permissionManager.getUsageStatsSettingsIntent())
                        } catch (_: Exception) {
                            Toast.makeText(context, "Unable to open Usage Access settings", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            item {
                PermissionCard(
                    title = "Display Over Other Apps",
                    description = "Required to show the blocking screen when a restricted " +
                                "app is opened outside its allowed window.",
                    icon = Icons.Outlined.Layers,
                    isGranted = permissionStatus.overlayGranted,
                    isCritical = true,
                    onRequest = {
                        try {
                            context.startActivity(permissionManager.getOverlaySettingsIntent())
                        } catch (_: Exception) {
                            Toast.makeText(context, "Unable to open Overlay settings", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            item {
                val batteryStatus = permissionStatus.batteryOptimizationStatus
                val isGranted = batteryStatus == BatteryOptimizationStatus.GRANTED
                val badgeText = when (batteryStatus) {
                    BatteryOptimizationStatus.GRANTED -> "✓ Granted"
                    BatteryOptimizationStatus.NOT_GRANTED -> "Not Granted"
                    BatteryOptimizationStatus.UNABLE_TO_VERIFY -> "Unable to Verify"
                }
                val badgeColor = when (batteryStatus) {
                    BatteryOptimizationStatus.GRANTED -> AllowedGreen
                    BatteryOptimizationStatus.NOT_GRANTED -> WarningAmber
                    BatteryOptimizationStatus.UNABLE_TO_VERIFY -> WarningAmber
                }
                val buttonText = when (batteryStatus) {
                    BatteryOptimizationStatus.UNABLE_TO_VERIFY -> "Open Settings"
                    else -> "Grant Permission"
                }

                PermissionCard(
                    title = "Battery Optimization Exemption",
                    description = "Recommended for reliable background enforcement. " +
                                "Prevents the system from stopping the enforcement service.",
                    icon = Icons.Outlined.BatteryChargingFull,
                    isGranted = isGranted,
                    isCritical = false,
                    statusBadgeText = badgeText,
                    statusBadgeColor = badgeColor,
                    buttonText = buttonText,
                    onRequest = {
                        val launched = permissionManager.openBatteryOptimizationSettings(context)
                        if (!launched) {
                            Toast.makeText(
                                context,
                                "Unable to open battery settings automatically. Please configure battery optimization manually in device Settings.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
            }

            item {
                PermissionCard(
                    title = "Notifications",
                    description = "Required for the enforcement service notification. " +
                                "Shows ongoing protection status.",
                    icon = Icons.Outlined.Notifications,
                    isGranted = permissionStatus.notificationPermissionGranted,
                    isCritical = false,
                    onRequest = {
                        context.startActivity(permissionManager.getNotificationSettingsIntent())
                    }
                )
            }

            item {
                TextButton(
                    onClick = onRefreshPermissions,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Refresh Permission Status")
                }
            }

            // ─── Motivation & Mindset Section ───
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Motivation & Mindset",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                Card(
                    onClick = onNavigateToMotivationalWallpapers,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FormatQuote,
                            contentDescription = null,
                            tint = AegisPurple,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Motivational Wallpapers",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Configure motivational wallpapers & quotes that shuffle when restricted apps are launched",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }
                }
            }

            // ─── Enforcement Info ───
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Enforcement Information",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "How Enforcement Works",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Ekagra uses Android's UsageStatsManager API to detect the current " +
                            "foreground application. When a restricted app is detected outside " +
                            "its allowed time window, Ekagra immediately shows a blocking screen.\n\n" +
                            "A foreground service runs to perform periodic checks. The service " +
                            "automatically restarts after device reboots if an active commitment exists.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // ─── Privacy ───
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Privacy",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        InfoRow(Icons.Outlined.CloudOff, "No cloud sync", "All data is stored locally")
                        Spacer(Modifier.height(8.dp))
                        InfoRow(Icons.Outlined.PersonOff, "No accounts", "No login or registration required")
                        Spacer(Modifier.height(8.dp))
                        InfoRow(Icons.Outlined.AnalyticsOutlined, "No analytics", "No usage data collected or transmitted")
                        Spacer(Modifier.height(8.dp))
                        InfoRow(Icons.Outlined.Storage, "Local only", "Schedules and commitment state stored on device")
                    }
                }
            }

            // ─── What Happens If ───
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "What Happens If...",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ScenarioItem(
                            "Permissions are revoked",
                            "Enforcement pauses but the commitment remains. " +
                            "Re-granting permissions resumes enforcement. " +
                            "The 7-day timer continues regardless."
                        )
                        ScenarioItem(
                            "The phone reboots",
                            "The enforcement service restarts automatically via boot receiver. " +
                            "The commitment is stored in durable database storage."
                        )
                        ScenarioItem(
                            "Ekagra is force-stopped",
                            "Enforcement temporarily stops. Opening Ekagra or the next boot " +
                            "restarts enforcement. The commitment is not affected."
                        )
                        ScenarioItem(
                            "App data is cleared",
                            "This WILL erase the commitment and all schedules. " +
                            "This is a known limitation of app-level enforcement."
                        )
                        ScenarioItem(
                            "The system clock is changed",
                            "Ekagra uses both wall-clock and monotonic elapsed time " +
                            "to validate the commitment, making it resistant to simple " +
                            "clock changes. After a reboot, only wall-clock time is available."
                        )
                    }
                }
            }

            // ─── About ───
            item {
                Spacer(Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Ekagra",
                            style = MaterialTheme.typography.titleLarge,
                            color = AegisPurple,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Version 1.0.0",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            "Weekly-Locked App Scheduler",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextDisabled
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionCard(
    title: String,
    description: String,
    icon: ImageVector,
    isGranted: Boolean,
    isCritical: Boolean,
    statusBadgeText: String? = null,
    statusBadgeColor: Color? = null,
    buttonText: String = "Grant Permission",
    onRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (!isGranted && isCritical) {
                BlockedRed.copy(alpha = 0.08f)
            } else {
                DarkSurface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                icon, null,
                tint = if (isGranted) AllowedGreen else if (isCritical) BlockedRed else WarningAmber,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    if (statusBadgeText != null) {
                        Text(
                            statusBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusBadgeColor ?: if (isGranted) AllowedGreen else WarningAmber
                        )
                    } else if (isGranted) {
                        Text("✓ Granted", style = MaterialTheme.typography.labelSmall, color = AllowedGreen)
                    } else if (isCritical) {
                        Text("Required", style = MaterialTheme.typography.labelSmall, color = BlockedRed)
                    } else {
                        Text("Recommended", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                if (!isGranted) {
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onRequest,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = AegisPurple.copy(alpha = 0.15f),
                            contentColor = AegisPurple
                        )
                    ) {
                        Text(buttonText)
                    }
                }
            }
        }
    }
}

@Composable
fun InfoRow(icon: ImageVector, title: String, description: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = AegisPurple, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
fun ScenarioItem(scenario: String, explanation: String) {
    Column {
        Text(
            "• $scenario",
            style = MaterialTheme.typography.titleSmall,
            color = WarningAmber,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            explanation,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

private val Icons.Outlined.AnalyticsOutlined: ImageVector
    get() = Icons.Outlined.Analytics
