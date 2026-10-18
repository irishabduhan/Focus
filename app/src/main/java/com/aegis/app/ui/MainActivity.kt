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
    val commitmentState by viewModel.commitmentState.collectAsState()
    val draftSchedules by viewModel.draftSchedules.collectAsState()
    val remainingTime by viewModel.remainingTime.collectAsState()
    val appStatuses by viewModel.appStatuses.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val installedApps by viewModel.filteredApps.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val editingSchedule by viewModel.editingSchedule.collectAsState()

    // Ensure enforcement is running
    LaunchedEffect(commitmentState) {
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
                    onNavigateToApps = { navController.navigate("app_selection") },
                    onNavigateToSettings = { navController.navigate("settings") },
                    onNavigateToCommit = { navController.navigate("commitment") },
                    onNavigateToScheduleEditor = { schedule ->
                        viewModel.startEditingSchedule(schedule)
                        navController.navigate("schedule_editor")
                    }
                )
            }

            composable("app_selection") {
                AppSelectionScreen(
                    installedApps = installedApps,
                    draftSchedules = draftSchedules,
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
                    onRefreshPermissions = viewModel::refreshPermissions
                )
            }
        }
    }
}
