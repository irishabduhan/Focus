package com.aegis.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.TrustedApprover
import com.aegis.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestUnlockScreen(
    committedSchedules: List<AppSchedule>,
    trustedApprovers: List<TrustedApprover>,
    onRequestSubmitted: (selectedPackages: List<String>, selectedNames: List<String>) -> Unit,
    onNavigateBack: () -> Unit
) {
    val selectedPackages = remember { mutableStateListOf<String>() }

    val approver1 = trustedApprovers.find { it.slot == com.aegis.app.domain.model.ApproverSlot.APPROVER_1 }
    val approver2 = trustedApprovers.find { it.slot == com.aegis.app.domain.model.ApproverSlot.APPROVER_2 }
    val hasTwoApprovers = approver1?.status == com.aegis.app.domain.model.ApproverStatus.CONNECTED &&
            approver2?.status == com.aegis.app.domain.model.ApproverStatus.CONNECTED

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Request 30-Minute Unlock") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        containerColor = DarkBackground,
        bottomBar = {
            Surface(color = DarkSurface, shadowElevation = 8.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Button(
                        onClick = {
                            val names = committedSchedules
                                .filter { selectedPackages.contains(it.packageName) }
                                .map { it.appName }
                            onRequestSubmitted(selectedPackages.toList(), names)
                        },
                        enabled = hasTwoApprovers && selectedPackages.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPurple),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.LockOpen, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (!hasTwoApprovers) "Requires 2 Connected Approvers"
                            else if (selectedPackages.isEmpty()) "Select Apps to Unlock"
                            else "Send Request (${selectedPackages.size} apps • 30 mins)",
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceElevated)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, null, tint = AegisPurple, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Dual-Approval Policy", fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "• Duration: Exactly 30 minutes from approval.\n" +
                            "• Requirement: Both registered approvers (${approver1?.approverDisplayName ?: "Mother"} and ${approver2?.approverDisplayName ?: "Sister"}) must approve.\n" +
                            "• Schedule: Your 7-day commitment remains intact and active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            item {
                Text(
                    "Select Restricted Applications",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }

            if (committedSchedules.isEmpty()) {
                item {
                    Text("No restricted applications committed.", color = TextSecondary)
                }
            } else {
                items(committedSchedules, key = { it.packageName }) { schedule ->
                    val isChecked = selectedPackages.contains(schedule.packageName)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isChecked) AegisPurpleDark.copy(alpha = 0.3f) else DarkSurface
                        ),
                        onClick = {
                            if (isChecked) selectedPackages.remove(schedule.packageName)
                            else selectedPackages.add(schedule.packageName)
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(schedule.appName, fontWeight = FontWeight.Medium, color = TextPrimary)
                                Text(schedule.packageName, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { check ->
                                    if (check) selectedPackages.add(schedule.packageName)
                                    else selectedPackages.remove(schedule.packageName)
                                },
                                colors = CheckboxDefaults.colors(checkedColor = AegisPurple)
                            )
                        }
                    }
                }
            }
        }
    }
}
