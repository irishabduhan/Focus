package com.aegis.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.aegis.app.enforcement.EnforcementService
import com.aegis.app.ui.screens.*
import com.aegis.app.ui.theme.AegisTheme
import com.aegis.app.ui.theme.DarkBackground
import com.aegis.app.ui.viewmodel.AegisViewModel
import com.aegis.app.ui.viewmodel.UiEvent
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AegisTheme {
                AegisApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Ensure enforcement is running when app comes to foreground
    }
}

@Composable
fun AegisApp() {
    val navController = rememberNavController()
    val viewModel: AegisViewModel = viewModel()
    val snackbarHostState = remember { SnackbarHostState() }

    // Collect commitment state
    // Collect commitment and dual-approval state
    val commitmentState by viewModel.commitmentState.collectAsState()
    val draftSchedules by viewModel.draftSchedules.collectAsState()
    val remainingTime by viewModel.remainingTime.collectAsState()
    val appStatuses by viewModel.appStatuses.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val installedApps by viewModel.filteredApps.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val editingSchedule by viewModel.editingSchedule.collectAsState()

    val currentUserProfile by viewModel.currentUserProfile.collectAsState()
    val trustedApprovers by viewModel.trustedApprovers.collectAsState()
    val ownerUnlockRequests by viewModel.ownerUnlockRequests.collectAsState()
    val approverPendingRequests by viewModel.approverPendingRequests.collectAsState()
    val activeTemporaryAuth by viewModel.activeTemporaryAuthorization.collectAsState()
    val accessCycles by viewModel.accessCycles.collectAsState()
    val isMotivationalWallpapersEnabled by viewModel.isMotivationalWallpapersEnabled.collectAsState()
    val motivationalWallpapers by viewModel.motivationalWallpapers.collectAsState()

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                viewModel.ensureEnforcementRunning()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Ensure enforcement is running
    LaunchedEffect(commitmentState, accessCycles) {
        viewModel.ensureEnforcementRunning()
    }

    // Handle UI events
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collectLatest { event ->
            when (event) {
                is UiEvent.Error -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.Message -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.CommitmentCreated -> {
                    snackbarHostState.showSnackbar("Schedule committed for 7 days!")
                    navController.popBackStack("dashboard", inclusive = false)
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = DarkBackground
    ) { _ ->
        NavHost(
            navController = navController,
            startDestination = "dashboard"
        ) {
            composable("dashboard") {
                DashboardScreen(
                    commitmentState = commitmentState,
                    draftSchedules = draftSchedules,
                    remainingTime = remainingTime,
                    appStatuses = appStatuses,
                    permissionStatus = permissionStatus,
                    activeTemporaryAuth = activeTemporaryAuth,
                    currentUserProfile = currentUserProfile,
                    trustedApprovers = trustedApprovers,
                    ownerUnlockRequests = ownerUnlockRequests,
                    approverPendingRequestsCount = approverPendingRequests.size,
                    accessCycles = accessCycles,
                    onToggleAccessCycle = viewModel::toggleAccessCycle,
                    onNavigateToApps = { navController.navigate("app_selection") },
                    onNavigateToSettings = { navController.navigate("settings") },
                    onNavigateToCommit = { navController.navigate("commitment") },
                    onNavigateToScheduleEditor = { schedule ->
                        viewModel.startEditingSchedule(schedule)
                        navController.navigate("schedule_editor")
                    },
                    onNavigateToAuth = { navController.navigate("auth") },
                    onNavigateToApprovers = { navController.navigate("approvers") },
                    onNavigateToRequestUnlock = { navController.navigate("request_unlock") },
                    onNavigateToApproverDashboard = { navController.navigate("approver_dashboard") }
                )
            }

            composable("auth") {
                AuthScreen(
                    onRegister = { email, pass, userId, displayName ->
                        viewModel.register(email, pass, userId, displayName) {
                            navController.popBackStack()
                        }
                    },
                    onSignIn = { email, pass ->
                        viewModel.signIn(email, pass) {
                            navController.popBackStack()
                        }
                    },
                    onGoogleSignIn = { idToken ->
                        viewModel.signInWithGoogleIdToken(idToken) {
                            navController.popBackStack()
                        }
                    },
                    onGoogleAccountInfo = { email, displayName, googleId ->
                        viewModel.signInWithGoogleAccountInfo(email, displayName, googleId) {
                            navController.popBackStack()
                        }
                    },
                    onCheckUserId = viewModel::checkUserId,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable("approvers") {
                TrustedApproversScreen(
                    approvers = trustedApprovers,
                    currentUser = currentUserProfile,
                    onSearchUser = viewModel::searchUser,
                    onAssignApprover = viewModel::assignApprover,
                    onCreateInvitation = viewModel::createInvitation,
                    onAcceptInvitation = { code ->
                        viewModel.acceptInvitation(code) {
                            navController.popBackStack()
                        }
                    },
                    onRevokeApprover = viewModel::revokeApprover,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable("request_unlock") {
                RequestUnlockScreen(
                    committedSchedules = commitmentState.committedSchedules,
                    trustedApprovers = trustedApprovers,
                    onRequestSubmitted = { selectedPackages, selectedNames ->
                        viewModel.request30MinuteUnlock(selectedPackages, selectedNames) {
                            navController.popBackStack()
                        }
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable("approver_dashboard") {
                ApproverDashboardScreen(
                    currentUserId = currentUserProfile?.uid ?: "",
                    pendingRequests = approverPendingRequests,
                    onSubmitDecision = viewModel::submitApproverDecision,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable("app_selection") {
                val committedPackages = commitmentState.committedSchedules
                    .filter { it.isCommitted() }
                    .map { it.packageName }
                    .toSet()

                AppSelectionScreen(
                    installedApps = installedApps,
                    draftSchedules = draftSchedules,
                    committedPackages = committedPackages,
                    searchQuery = searchQuery,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onAppSelected = viewModel::addAppToSchedule,
                    onAppRemoved = viewModel::removeAppFromSchedule,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable("schedule_editor") {
                val schedule = editingSchedule
                if (schedule != null) {
                    ScheduleEditorScreen(
                        schedule = schedule,
                        accessCycle = accessCycles[schedule.packageName],
                        isCommitted = schedule.isCommitted(),
                        onToggleAccessCycle = { enabled ->
                            viewModel.toggleAccessCycle(schedule.packageName, enabled)
                        },
                        onSelectRestrictionMode = { mode ->
                            viewModel.setRestrictionMode(schedule.packageName, mode)
                        },
                        onUpdateModeADurations = { block, allow ->
                            viewModel.setModeADurations(schedule.packageName, block, allow)
                        },
                        onUpdateModeBDurations = { allow, block ->
                            viewModel.setModeBDurations(schedule.packageName, allow, block)
                        },
                        onUpdateAllowedDuration = { allowed ->
                            viewModel.setAllowedDuration(schedule.packageName, allowed)
                        },
                        onUpdateBlockedDuration = { blocked ->
                            viewModel.setBlockedDuration(schedule.packageName, blocked)
                        },
                        onUpdateCycleDuration = { duration ->
                            viewModel.setAccessCycleDuration(schedule.packageName, duration)
                        },
                        onAddWindow = { window ->
                            viewModel.addTimeWindow(schedule.packageName, window)
                        },
                        onRemoveWindow = { index ->
                            viewModel.removeTimeWindow(schedule.packageName, index)
                        },
                        onUpdateWindow = { index, window ->
                            viewModel.updateTimeWindow(schedule.packageName, index, window)
                        },
                        onNavigateBack = {
                            viewModel.stopEditingSchedule()
                            navController.popBackStack()
                        }
                    )
                }
            }

            composable("commitment") {
                CommitmentScreen(
                    schedules = draftSchedules,
                    permissionStatus = permissionStatus,
                    onCommit = viewModel::commitSchedules,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable("settings") {
                SettingsScreen(
                    permissionStatus = permissionStatus,
                    permissionManager = viewModel.getPermissionManager(),
                    onNavigateBack = { navController.popBackStack() },
                    onRefreshPermissions = viewModel::refreshPermissions,
                    onNavigateToMotivationalWallpapers = { navController.navigate("motivational_settings") }
                )
            }

            composable("motivational_settings") {
                MotivationalSettingsScreen(
                    isEnabled = isMotivationalWallpapersEnabled,
                    wallpapers = motivationalWallpapers,
                    onToggleEnabled = viewModel::toggleMotivationalWallpapers,
                    onAddCustomWallpaper = viewModel::addCustomMotivationalWallpaper,
                    onDeleteCustomWallpaper = viewModel::deleteCustomMotivationalWallpaper,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
