package com.aegis.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aegis.app.domain.model.*
import com.aegis.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrustedApproversScreen(
    approvers: List<TrustedApprover>,
    currentUser: UserProfile?,
    onSearchUser: suspend (String) -> UserProfile?,
    onAssignApprover: (ApproverSlot, UserProfile) -> Unit,
    onCreateInvitation: (ApproverSlot, (String) -> Unit) -> Unit,
    onAcceptInvitation: (String) -> Unit,
    onRevokeApprover: (ApproverSlot) -> Unit,
    onNavigateBack: () -> Unit
) {
    var showAddDialogForSlot by remember { mutableStateOf<ApproverSlot?>(null) }
    var showAcceptDialog by remember { mutableStateOf(false) }
    var generatedCodeDialog by remember { mutableStateOf<Pair<ApproverSlot, String>?>(null) }

    val approver1 = approvers.find { it.slot == ApproverSlot.APPROVER_1 }
        ?: TrustedApprover(slot = ApproverSlot.APPROVER_1)
    val approver2 = approvers.find { it.slot == ApproverSlot.APPROVER_2 }
        ?: TrustedApprover(slot = ApproverSlot.APPROVER_2)

    val connectedCount = listOf(approver1, approver2).count { it.status == ApproverStatus.CONNECTED }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trusted Approvers") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showAcceptDialog = true }) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "Enter Invitation Code")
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (connectedCount == 2) Icons.Filled.VerifiedUser else Icons.Filled.Security,
                                contentDescription = null,
                                tint = if (connectedCount == 2) AllowedGreen else WarningAmber,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    if (connectedCount == 2) "Dual-Approval Protection Active" else "Setup Required ($connectedCount / 2)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    "Exactly two trusted approvers (e.g. Mother & Sister) are required before any 30-minute unlock can be requested.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            item {
                ApproverSlotCard(
                    slot = ApproverSlot.APPROVER_1,
                    approver = approver1,
                    onConfigure = { showAddDialogForSlot = ApproverSlot.APPROVER_1 },
                    onRevoke = { onRevokeApprover(ApproverSlot.APPROVER_1) }
                )
            }

            item {
                ApproverSlotCard(
                    slot = ApproverSlot.APPROVER_2,
                    approver = approver2,
                    onConfigure = { showAddDialogForSlot = ApproverSlot.APPROVER_2 },
                    onRevoke = { onRevokeApprover(ApproverSlot.APPROVER_2) }
                )
            }

            item {
                OutlinedButton(
                    onClick = { showAcceptDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Key, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Enter Invitation Code to Approve Someone Else")
                }
            }
        }
    }

    // Dialog for adding approver via UserID or Invitation
    if (showAddDialogForSlot != null) {
        val slot = showAddDialogForSlot!!
        AddApproverDialog(
            slot = slot,
            onDismiss = { showAddDialogForSlot = null },
            onSearchUser = onSearchUser,
            onAssignUser = { user ->
                onAssignApprover(slot, user)
                showAddDialogForSlot = null
            },
            onCreateInvitation = {
                onCreateInvitation(slot) { code ->
                    showAddDialogForSlot = null
                    generatedCodeDialog = Pair(slot, code)
                }
            }
        )
    }

    // Dialog for displaying generated single-use code
    if (generatedCodeDialog != null) {
        val (slot, code) = generatedCodeDialog!!
        AlertDialog(
            onDismissRequest = { generatedCodeDialog = null },
            title = { Text("Invitation for ${slot.displayName}") },
            text = {
                Column {
                    Text("Share this single-use code with your ${slot.displayName}:", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DarkSurfaceVariant)
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            code,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = AegisPurpleLight,
                            letterSpacing = androidx.compose.ui.unit.TextUnit(4f, androidx.compose.ui.unit.TextUnitType.Sp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Expires in 24 hours. They must enter this code in their Ekagra app.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = { generatedCodeDialog = null }) {
                    Text("Done")
                }
            }
        )
    }

    // Dialog to accept invitation
    if (showAcceptDialog) {
        var inputCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAcceptDialog = false },
            title = { Text("Accept Approver Invitation") },
            text = {
                Column {
                    Text("Enter the 8-character code shared by the person who invited you:")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = inputCode,
                        onValueChange = { inputCode = it.uppercase() },
                        label = { Text("Invitation Code") },
                        placeholder = { Text("e.g. A1B2C3D4") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (inputCode.isNotBlank()) {
                            onAcceptInvitation(inputCode.trim())
                            showAcceptDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisPurple)
                ) {
                    Text("Accept")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAcceptDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ApproverSlotCard(
    slot: ApproverSlot,
    approver: TrustedApprover,
    onConfigure: () -> Unit,
    onRevoke: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                when (approver.status) {
                                    ApproverStatus.CONNECTED -> AllowedGreen.copy(alpha = 0.2f)
                                    ApproverStatus.INVITED -> WarningAmber.copy(alpha = 0.2f)
                                    else -> TextDisabled.copy(alpha = 0.2f)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Person,
                            contentDescription = null,
                            tint = when (approver.status) {
                                ApproverStatus.CONNECTED -> AllowedGreen
                                ApproverStatus.INVITED -> WarningAmber
                                else -> TextDisabled
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(slot.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(
                            when (approver.status) {
                                ApproverStatus.CONNECTED -> "Connected • @${approver.approverPublicUserId}"
                                ApproverStatus.INVITED -> "Invitation Pending (Code: ${approver.invitationCode ?: "active"})"
                                ApproverStatus.UNCONFIGURED -> "Not Connected"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when (approver.status) {
                                ApproverStatus.CONNECTED -> AllowedGreen
                                ApproverStatus.INVITED -> WarningAmber
                                else -> TextSecondary
                            }
                        )
                    }
                }

                if (approver.status == ApproverStatus.CONNECTED) {
                    IconButton(onClick = onRevoke) {
                        Icon(Icons.Filled.Close, contentDescription = "Revoke", tint = BlockedRed)
                    }
                } else {
                    Button(
                        onClick = onConfigure,
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPurple),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(if (approver.status == ApproverStatus.INVITED) "Change" else "Add")
                    }
                }
            }

            if (approver.status == ApproverStatus.CONNECTED && approver.approverDisplayName != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Name: ${approver.approverDisplayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun AddApproverDialog(
    slot: ApproverSlot,
    onDismiss: () -> Unit,
    onSearchUser: suspend (String) -> UserProfile?,
    onAssignUser: (UserProfile) -> Unit,
    onCreateInvitation: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var searchResult by remember { mutableStateOf<UserProfile?>(null) }
    var searchPerformed by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect ${slot.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Option 1: Search by Ekagra public UserID", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            searchPerformed = false
                        },
                        placeholder = { Text("e.g. mom_sunita") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (searchQuery.isBlank()) return@Button
                            scope.launch {
                                isSearching = true
                                searchResult = onSearchUser(searchQuery)
                                searchPerformed = true
                                isSearching = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AegisPurple)
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Search")
                        }
                    }
                }

                if (searchPerformed) {
                    if (searchResult != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = DarkSurfaceElevated),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(searchResult!!.displayName, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    Text("@${searchResult!!.publicUserId}", style = MaterialTheme.typography.bodySmall, color = AegisPurpleLight)
                                }
                                Button(
                                    onClick = { onAssignUser(searchResult!!) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AllowedGreen)
                                ) {
                                    Text("Select")
                                }
                            }
                        }
                    } else {
                        Text("No registered user found with UserID '@$searchQuery'", color = BlockedRed, style = MaterialTheme.typography.bodySmall)
                    }
                }

                HorizontalDivider(color = DarkSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))

                Text("Option 2: Generate 24-hour Invitation Code", style = MaterialTheme.typography.titleSmall)
                Text("Generate a secure code for your ${slot.displayName} to enter inside their Ekagra app.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Button(
                    onClick = onCreateInvitation,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors()
                ) {
                    Icon(Icons.Filled.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate Single-Use Code")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
