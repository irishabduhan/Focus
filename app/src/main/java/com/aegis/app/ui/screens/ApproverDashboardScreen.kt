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
import com.aegis.app.domain.model.*
import com.aegis.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApproverDashboardScreen(
    currentUserId: String,
    pendingRequests: List<UnlockRequest>,
    onSubmitDecision: (requestId: String, decision: ApproverDecision, reason: String?) -> Unit,
    onNavigateBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Approver Dashboard") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceElevated)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Pending Requests Requiring Your Decision",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Review temporary access requests from people who trust you. Both you and the second approver must approve to grant 30 minutes of access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            if (pendingRequests.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.CheckCircleOutline, null, tint = AllowedGreen, modifier = Modifier.size(56.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("No pending unlock requests", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("You are all caught up!", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            } else {
                items(pendingRequests, key = { it.requestId }) { req ->
                    ApproverRequestCard(
                        request = req,
                        currentUserId = currentUserId,
                        onApprove = { onSubmitDecision(req.requestId, ApproverDecision.APPROVE, null) },
                        onReject = { reason -> onSubmitDecision(req.requestId, ApproverDecision.REJECT, reason) }
                    )
                }
            }
        }
    }
}

@Composable
fun ApproverRequestCard(
    request: UnlockRequest,
    currentUserId: String,
    onApprove: () -> Unit,
    onReject: (String) -> Unit
) {
    var showRejectDialog by remember { mutableStateOf(false) }
    val myDecision = request.approvals[currentUserId]
    val alreadyDecided = myDecision != null
    val isExpired = request.hasExpired()

    val dateFormat = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "${request.ownerDisplayName} (@${request.ownerPublicUserId})",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        "Created: ${dateFormat.format(Date(request.createdAt))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                Surface(
                    color = when (request.status) {
                        UnlockRequestStatus.APPROVED -> AllowedGreen.copy(alpha = 0.2f)
                        UnlockRequestStatus.REJECTED -> BlockedRed.copy(alpha = 0.2f)
                        UnlockRequestStatus.EXPIRED -> TextDisabled.copy(alpha = 0.2f)
                        else -> WarningAmber.copy(alpha = 0.2f)
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        when (request.status) {
                            UnlockRequestStatus.PENDING -> "Needs Review"
                            UnlockRequestStatus.ONE_APPROVAL_RECEIVED -> "1/2 Approved"
                            UnlockRequestStatus.APPROVED -> "Approved"
                            UnlockRequestStatus.REJECTED -> "Rejected"
                            UnlockRequestStatus.EXPIRED -> "Expired"
                            UnlockRequestStatus.CANCELLED -> "Cancelled"
                        },
                        color = when (request.status) {
                            UnlockRequestStatus.APPROVED -> AllowedGreen
                            UnlockRequestStatus.REJECTED -> BlockedRed
                            UnlockRequestStatus.EXPIRED -> TextDisabled
                            else -> WarningAmber
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = DarkSurfaceVariant)
            Spacer(Modifier.height(12.dp))

            Text("Requested Apps (30 minutes):", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            request.appDisplayNames.forEach { name ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Circle, null, Modifier.size(6.dp), tint = AegisPurpleLight)
                    Spacer(Modifier.width(8.dp))
                    Text(name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
            }

            Spacer(Modifier.height(12.dp))

            // Action Buttons
            if (!alreadyDecided && !isExpired && (request.status == UnlockRequestStatus.PENDING || request.status == UnlockRequestStatus.ONE_APPROVAL_RECEIVED)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { showRejectDialog = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BlockedRed),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Reject")
                    }

                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AllowedGreen),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Approve 30m")
                    }
                }
            } else {
                val statusText = if (alreadyDecided) {
                    "You voted: ${myDecision?.decision?.name}"
                } else if (isExpired) {
                    "Request Expired"
                } else {
                    "Resolved"
                }
                Text(statusText, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }

    if (showRejectDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("Reject Unlock Request") },
            text = {
                Column {
                    Text("Provide an optional reason for the owner:")
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        placeholder = { Text("e.g. Focus on studying first") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReject(reason)
                        showRejectDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BlockedRed)
                ) {
                    Text("Confirm Reject")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
