package com.aegis.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegis.app.domain.engine.AccessResult
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CommitmentState
import com.aegis.app.enforcement.PermissionManager
import com.aegis.app.ui.theme.*
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    commitmentState: CommitmentState,
    draftSchedules: List<AppSchedule>,
    remainingTime: Long,
    appStatuses: Map<String, AccessResult>,
    permissionStatus: PermissionManager.PermissionStatus,
    activeTemporaryAuth: com.aegis.app.domain.model.TemporaryAuthorization?,
    currentUserProfile: com.aegis.app.domain.model.UserProfile?,
    trustedApprovers: List<com.aegis.app.domain.model.TrustedApprover>,
    ownerUnlockRequests: List<com.aegis.app.domain.model.UnlockRequest>,
    approverPendingRequestsCount: Int,
    accessCycles: Map<String, com.aegis.app.domain.model.AppAccessCycle> = emptyMap(),
    onToggleAccessCycle: (String, Boolean) -> Unit = { _, _ -> },
    onNavigateToApps: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToCommit: () -> Unit,
    onNavigateToScheduleEditor: (AppSchedule) -> Unit,
    onNavigateToAuth: () -> Unit,
    onNavigateToApprovers: () -> Unit,
    onNavigateToRequestUnlock: () -> Unit,
    onNavigateToApproverDashboard: () -> Unit
) {
    val isCommitted = commitmentState.isActive && remainingTime > 0
    val schedules = if (isCommitted) commitmentState.committedSchedules else draftSchedules

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Shield,
                            contentDescription = null,
                            tint = AegisPurple,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Ekagra", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    if (approverPendingRequestsCount > 0) {
                        IconButton(onClick = onNavigateToApproverDashboard) {
                            BadgedBox(badge = { Badge { Text("$approverPendingRequestsCount") } }) {
                                Icon(Icons.Filled.Notifications, "Pending Approvals", tint = WarningAmber)
                            }
                        }
                    } else {
                        IconButton(onClick = onNavigateToApproverDashboard) {
                            Icon(Icons.Outlined.CheckCircle, "Approver Dashboard")
                        }
                    }
                    IconButton(onClick = onNavigateToApprovers) {
                        Icon(Icons.Outlined.People, "Trusted Approvers")
                    }
                    IconButton(onClick = onNavigateToAuth) {
                        Icon(
                            if (currentUserProfile != null) Icons.Filled.AccountCircle else Icons.Outlined.AccountCircle,
                            "Account",
                            tint = if (currentUserProfile != null) AegisPurpleLight else TextSecondary
                        )
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Outlined.Settings, "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground
                )
            )
        },
        containerColor = DarkBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToApps,
                containerColor = AegisPurple,
                contentColor = Color.White
            ) {
                Icon(Icons.Filled.Add, "Add apps")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // ─── Commitment Status Card ───
            item {
                CommitmentStatusCard(
                    isCommitted = isCommitted,
                    remainingTime = remainingTime,
                    commitmentState = commitmentState
                )
            }

            // ─── Permission Warning ───
            if (!permissionStatus.allCriticalGranted) {
                item {
                    PermissionWarningCard(
                        permissionStatus = permissionStatus,
                        onNavigateToSettings = onNavigateToSettings
                    )
                }
            }

            // ─── Stats Row ───
            item {
                val totalRestricted = (commitmentState.committedSchedules.map { it.packageName } + draftSchedules.map { it.packageName }).distinct().size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        modifier = Modifier.weight(1f),
                        title = "Restricted",
                        value = "$totalRestricted",
                        icon = Icons.Filled.AppBlocking,
                        color = AegisPurple
                    )
                    val blockedCount = appStatuses.values.count { it is AccessResult.Blocked }
                    StatCard(
                        modifier = Modifier.weight(1f),
                        title = "Blocked Now",
                        value = "$blockedCount",
                        icon = Icons.Filled.Block,
                        color = BlockedRed
                    )
                }
            }

            // ─── Active Temporary Unlock Banner (30 mins) ───
            if (activeTemporaryAuth != null && activeTemporaryAuth.remainingSeconds() > 0) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AllowedGreen.copy(alpha = 0.15f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.LockOpen, null, tint = AllowedGreen, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Temporary Unlock Active",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AllowedGreen
                                )
                                val remainingMin = (activeTemporaryAuth.remainingSeconds() / 60) + 1
                                Text(
                                    "~${remainingMin} min remaining for ${activeTemporaryAuth.allowedPackages.size} apps. Dual-approved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // ─── Request 30-Minute Unlock Button (During active commitment) ───
            if (isCommitted) {
                item {
                    val connectedCount = trustedApprovers.count { it.status == com.aegis.app.domain.model.ApproverStatus.CONNECTED }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceElevated)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Need Urgent Access?", fontWeight = FontWeight.Bold, color = TextPrimary)
                                    Text(
                                        if (connectedCount == 2)
                                            "Request a temporary 30-minute unlock requiring dual-approval."
                                        else
                                            "Connect 2 trusted approvers ($connectedCount/2) to enable dual-approval.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (connectedCount == 2) onNavigateToRequestUnlock()
                                        else onNavigateToApprovers()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (connectedCount == 2) AegisPurple else WarningAmber
                                    )
                                ) {
                                    Text(if (connectedCount == 2) "Request 30m" else "Setup Approvers")
                                }
                            }
                        }
                    }
                }
            }

            // ─── Draft Schedules Section (Apps pending commitment) ───
            if (draftSchedules.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "New Apps to Commit (${draftSchedules.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onNavigateToApps) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = "Add apps",
                                    tint = AegisPurple
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            FilledTonalButton(
                                onClick = onNavigateToCommit,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = AegisPurple.copy(alpha = 0.2f),
                                    contentColor = AegisPurple
                                )
                            ) {
                                Icon(Icons.Filled.Lock, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Commit (${draftSchedules.size})")
                            }
                        }
                    }
                }

                items(draftSchedules, key = { "draft_${it.packageName}" }) { schedule ->
                    AppScheduleCard(
                        schedule = schedule,
                        accessResult = appStatuses[schedule.packageName],
                        accessCycle = accessCycles[schedule.packageName],
                        isCommitted = false,
                        onClick = {
                            onNavigateToScheduleEditor(schedule)
                        }
                    )
                }
            }

            // ─── Committed Schedules Section ───
            if (commitmentState.committedSchedules.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Committed Schedules (${commitmentState.committedSchedules.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        if (draftSchedules.isEmpty()) {
                            IconButton(onClick = onNavigateToApps) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = "Add apps",
                                    tint = AegisPurple
                                )
                            }
                        }
                    }
                }

                items(commitmentState.committedSchedules, key = { "committed_${it.packageName}" }) { schedule ->
                    AppScheduleCard(
                        schedule = schedule,
                        accessResult = appStatuses[schedule.packageName],
                        accessCycle = accessCycles[schedule.packageName],
                        isCommitted = true,
                        onClick = {
                            onNavigateToScheduleEditor(schedule)
                        }
                    )
                }
            }

            // Empty state if both are empty
            if (draftSchedules.isEmpty() && commitmentState.committedSchedules.isEmpty()) {
                item {
                    EmptyScheduleCard(onNavigateToApps = onNavigateToApps)
                }
            }
        }
    }
}

@Composable
fun CommitmentStatusCard(
    isCommitted: Boolean,
    remainingTime: Long,
    commitmentState: CommitmentState
) {
    val gradient = if (isCommitted) {
        Brush.linearGradient(listOf(AegisPurpleDark, AegisPurple))
    } else {
        Brush.linearGradient(listOf(DarkSurfaceVariant, DarkSurfaceElevated))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(20.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isCommitted) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            if (isCommitted) "Commitment Active" else "Not Committed",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (isCommitted) "Schedules are locked" else "Configure your schedule, then commit",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }

                if (isCommitted && remainingTime > 0) {
                    Spacer(Modifier.height(16.dp))
                    CountdownDisplay(remainingTime)
                }
            }
        }
    }
}

@Composable
fun CountdownDisplay(remainingTimeMs: Long) {
    val days = remainingTimeMs / (24 * 60 * 60 * 1000)
    val hours = (remainingTimeMs % (24 * 60 * 60 * 1000)) / (60 * 60 * 1000)
    val minutes = (remainingTimeMs % (60 * 60 * 1000)) / (60 * 1000)
    val seconds = (remainingTimeMs % (60 * 1000)) / 1000

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        TimeUnit(days.toInt(), "DAYS")
        TimeUnit(hours.toInt(), "HRS")
        TimeUnit(minutes.toInt(), "MIN")
        TimeUnit(seconds.toInt(), "SEC")
    }
}

@Composable
fun TimeUnit(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.15f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                String.format("%02d", value),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.6f)
        )
    }
}

@Composable
fun PermissionWarningCard(
    permissionStatus: PermissionManager.PermissionStatus,
    onNavigateToSettings: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = WarningAmber.copy(alpha = 0.15f)
        ),
        onClick = onNavigateToSettings
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Warning,
                contentDescription = null,
                tint = WarningAmber,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Permissions Required",
                    style = MaterialTheme.typography.titleSmall,
                    color = WarningAmber
                )
                Text(
                    buildString {
                        if (!permissionStatus.usageStatsGranted) append("Usage Access • ")
                        if (!permissionStatus.overlayGranted) append("Overlay • ")
                    }.trimEnd(' ', '•'),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = WarningAmber
            )
        }
    }
}

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
                Text(title, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
    }
}

@Composable
fun EmptyScheduleCard(onNavigateToApps: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        onClick = onNavigateToApps
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Outlined.AddCircleOutline,
                contentDescription = null,
                tint = TextDisabled,
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "No apps restricted",
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary
            )
            Text(
                "Tap + to select apps to restrict",
                style = MaterialTheme.typography.bodySmall,
                color = TextDisabled
            )
        }
    }
}

@Composable
fun AppScheduleCard(
    schedule: AppSchedule,
    accessResult: AccessResult?,
    accessCycle: com.aegis.app.domain.model.AppAccessCycle? = null,
    isCommitted: Boolean,
    onClick: () -> Unit
) {
    val isCycleEnabled = accessCycle?.isEnabled == true

    val statusColor = when (accessResult) {
        is AccessResult.CycleAccessAllowed -> AllowedGreen
        is AccessResult.TemporarilyUnlocked -> AllowedGreen
        is AccessResult.Allowed -> AllowedGreen
        is AccessResult.Blocked -> {
            if (isCycleEnabled && accessCycle?.normalizedState() == com.aegis.app.domain.model.CycleAccessState.READY_TO_USE) {
                InfoBlue
            } else if (isCycleEnabled && accessCycle?.normalizedState() == com.aegis.app.domain.model.CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT) {
                WarningAmber
            } else if (isCycleEnabled && accessCycle?.normalizedState() == com.aegis.app.domain.model.CycleAccessState.BLOCKED_WAIT) {
                WarningAmber
            } else {
                BlockedRed
            }
        }
        else -> TextDisabled
    }

    val statusText = when (accessResult) {
        is AccessResult.CycleAccessAllowed -> {
            val min = accessResult.remainingSeconds / 60
            val sec = accessResult.remainingSeconds % 60
            String.format("In Use — %02d:%02d remaining", min, sec)
        }
        is AccessResult.TemporarilyUnlocked -> "Temporarily Unlocked (~${(accessResult.remainingSeconds / 60) + 1}m left)"
        is AccessResult.Allowed -> "Allowed until ${accessResult.windowEndsAt}"
        is AccessResult.Blocked -> {
            if (isCycleEnabled) {
                when (accessCycle?.normalizedState()) {
                    com.aegis.app.domain.model.CycleAccessState.READY_TO_USE -> {
                        if (accessCycle.restrictionMode == com.aegis.app.domain.model.RestrictionMode.MODE_A_BLOCK_FIRST) {
                            "Ready • Wait ${accessCycle.currentXMinutes}m on open, then ${accessCycle.currentYMinutes}m allowed"
                        } else {
                            "Ready to Use • ${accessCycle.currentXMinutes}m allowed on open"
                        }
                    }
                    com.aegis.app.domain.model.CycleAccessState.BLOCKED_WAIT -> {
                        val remSec = accessCycle.cooldownRemainingSeconds()
                        val min = remSec / 60
                        val sec = remSec % 60
                        String.format("Wait Active — %02d:%02d remaining (unlocks automatically)", min, sec)
                    }
                    com.aegis.app.domain.model.CycleAccessState.COOLDOWN -> {
                        val remSec = accessCycle.cooldownRemainingSeconds()
                        val min = remSec / 60
                        val sec = remSec % 60
                        String.format("Cooldown Active — %02d:%02d wait remaining", min, sec)
                    }
                    com.aegis.app.domain.model.CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT ->
                        "Cooldown Complete • Ready for next attempt"
                    com.aegis.app.domain.model.CycleAccessState.IN_USE_WINDOW ->
                        "Allowed Window Expired"
                    else -> accessResult.reason
                }
            } else if (accessResult.nextAllowedTime != null) {
                "Blocked • Next: ${accessResult.nextAllowedTime.format(DateTimeFormatter.ofPattern("EEE h:mm a"))}"
            } else {
                "Blocked • No upcoming window"
            }
        }
        else -> {
            if (isCycleEnabled) "On-Demand Cycle Active"
            else if (schedule.allowedWindows.isEmpty()) "No windows configured"
            else "Not active"
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Status indicator dot
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            schedule.appName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isCycleEnabled && accessCycle != null) {
                            Spacer(Modifier.width(6.dp))
                            val modeBadgeText = if (accessCycle.restrictionMode == com.aegis.app.domain.model.RestrictionMode.MODE_A_BLOCK_FIRST) {
                                "Mode A • Block First"
                            } else {
                                "Mode B • Use First"
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(AegisPurple.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    modeBadgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AegisPurpleLight,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        if (isCommitted) {
                            Spacer(Modifier.width(6.dp))
                            val remMs = schedule.remainingTimeMillis()
                            val totalSec = (remMs / 1000).coerceAtLeast(0)
                            val days = totalSec / (24 * 3600)
                            val hours = (totalSec % (24 * 3600)) / 3600
                            val commitBadgeText = when {
                                days > 0 -> "${days}d ${hours}h left"
                                hours > 0 -> "${hours}h left"
                                remMs > 0 -> "${(totalSec / 60)}m left"
                                else -> "Committed"
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DarkSurfaceElevated)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Lock, null, tint = AegisPurpleLight, modifier = Modifier.size(10.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        commitBadgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(DarkSurfaceElevated)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    "Draft",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                    Text(
                        statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor.copy(alpha = 0.9f)
                    )
                }
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = "Edit or View",
                    tint = TextDisabled
                )
            }

            if (schedule.allowedWindows.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = DarkSurfaceVariant)
                Spacer(Modifier.height(8.dp))

                schedule.allowedWindows.forEachIndexed { index, window ->
                    if (index > 0) Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = TextDisabled,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${window.startTime} – ${window.endTime}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            formatDays(window.daysOfWeek),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextDisabled,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

fun formatDays(days: Set<java.time.DayOfWeek>): String {
    if (days.size == 7) return "Every day"
    val weekdays = setOf(
        java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.TUESDAY,
        java.time.DayOfWeek.WEDNESDAY, java.time.DayOfWeek.THURSDAY,
        java.time.DayOfWeek.FRIDAY
    )
    val weekends = setOf(java.time.DayOfWeek.SATURDAY, java.time.DayOfWeek.SUNDAY)
    if (days == weekdays) return "Weekdays"
    if (days == weekends) return "Weekends"
    return days.sortedBy { it.value }
        .joinToString(", ") { it.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() } }
}
