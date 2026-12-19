package com.aegis.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.enforcement.PermissionManager
import com.aegis.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommitmentScreen(
    schedules: List<AppSchedule>,
    permissionStatus: PermissionManager.PermissionStatus,
    onCommit: () -> Unit,
    onNavigateBack: () -> Unit
) {
    var confirmChecked by remember { mutableStateOf(false) }
    var understandChecked by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Commit Schedule") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        containerColor = DarkBackground,
        bottomBar = {
            Surface(
                color = DarkSurface,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Button(
                        onClick = onCommit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        enabled = confirmChecked && understandChecked && permissionStatus.allCriticalGranted,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AegisPurple,
                            disabledContainerColor = AegisPurple.copy(alpha = 0.3f)
                        )
                    ) {
                        Icon(Icons.Filled.Lock, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Commit for 7 Days",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp, top = 8.dp)
        ) {
            // Warning card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        WarningAmber.copy(alpha = 0.15f),
                                        BlockedRed.copy(alpha = 0.1f)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Filled.Lock,
                                null,
                                tint = WarningAmber,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Seven-Day Commitment",
                                style = MaterialTheme.typography.headlineSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Once committed, you will NOT be able to:\n" +
                                "• Edit or remove app restrictions\n" +
                                "• Add new allowed time windows\n" +
                                "• Disable enforcement\n" +
                                "• Reset the 7-day timer\n\n" +
                                "Schedules remain locked for exactly 7 days.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Platform limitations
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = InfoBlue.copy(alpha = 0.1f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Info, null, tint = InfoBlue, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Platform Limitations",
                                style = MaterialTheme.typography.titleSmall,
                                color = InfoBlue
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "On a normal Android device, enforcement relies on permissions " +
                            "you control. The commitment cannot be made truly tamper-proof:\n\n" +
                            "• You could revoke Usage Access or Overlay permissions\n" +
                            "• You could force-stop or uninstall Ekagra\n" +
                            "• You could clear app data\n\n" +
                            "Ekagra detects these actions and warns you, but cannot prevent " +
                            "a determined device owner from bypassing restrictions. " +
                            "The goal is to prevent impulsive changes, not physical lockout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InfoBlue.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // Permission status
            if (!permissionStatus.allCriticalGranted) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = BlockedRed.copy(alpha = 0.1f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Error, null, tint = BlockedRed, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Permissions Required",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BlockedRed
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Grant all required permissions before committing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Schedule summary
            item {
                Text(
                    "Schedules to Commit (${schedules.size} apps)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }

            items(schedules) { schedule ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            schedule.appName,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (schedule.allowedWindows.isEmpty()) {
                            Text(
                                "⛔ Always blocked",
                                style = MaterialTheme.typography.bodySmall,
                                color = BlockedRed
                            )
                        } else {
                            schedule.allowedWindows.forEach { window ->
                                Text(
                                    "✅ ${window.startTime} – ${window.endTime} (${formatDays(window.daysOfWeek)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AllowedGreen.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }

            // Confirmation checkboxes
            item {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = confirmChecked,
                        onCheckedChange = { confirmChecked = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = AegisPurple,
                            checkmarkColor = Color.White
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "I understand these schedules cannot be edited for 7 days",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = understandChecked,
                        onCheckedChange = { understandChecked = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = AegisPurple,
                            checkmarkColor = Color.White
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "I acknowledge the platform limitations of enforcement on a normal Android device",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}
