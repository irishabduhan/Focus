package com.aegis.app.ui.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aegis.app.AegisApplication
import com.aegis.app.data.apps.InstalledApp
import com.aegis.app.domain.engine.AccessResult
import com.aegis.app.domain.engine.ScheduleEvaluator
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CommitmentState
import com.aegis.app.domain.model.TimeWindow
import com.aegis.app.enforcement.EnforcementService
import com.aegis.app.enforcement.PermissionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Main ViewModel for the Aegis app.
 * Manages app selection, schedule editing, commitment, and enforcement state.
 */
class AegisViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AegisApplication
    private val repository = app.scheduleRepository
    private val evaluator = app.scheduleEvaluator
    private val permissionManager = app.permissionManager
    private val appListProvider = app.appListProvider

    // ─── State ───

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredApps: StateFlow<List<InstalledApp>> = combine(
        _installedApps, _searchQuery
    ) { apps, query ->
        if (query.isBlank()) apps
        else apps.filter {
            it.appName.contains(query, ignoreCase = true) ||
            it.packageName.contains(query, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val draftSchedules: StateFlow<List<AppSchedule>> = repository.getDraftSchedules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val commitmentState: StateFlow<CommitmentState> = repository.getCommitmentState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CommitmentState.EMPTY)

    private val _permissionStatus = MutableStateFlow(permissionManager.checkPermissions())
    val permissionStatus: StateFlow<PermissionManager.PermissionStatus> = _permissionStatus.asStateFlow()

    private val _appStatuses = MutableStateFlow<Map<String, AccessResult>>(emptyMap())
    val appStatuses: StateFlow<Map<String, AccessResult>> = _appStatuses.asStateFlow()

    private val _remainingTime = MutableStateFlow(0L)
    val remainingTime: StateFlow<Long> = _remainingTime.asStateFlow()

    private val _uiEvent = MutableSharedFlow<UiEvent>()
    val uiEvent: SharedFlow<UiEvent> = _uiEvent.asSharedFlow()

    // ─── Currently editing ───
    private val _editingSchedule = MutableStateFlow<AppSchedule?>(null)
    val editingSchedule: StateFlow<AppSchedule?> = _editingSchedule.asStateFlow()

    init {
        loadInstalledApps()
        startPeriodicUpdates()
    }

    // ─── App Loading ───

    fun loadInstalledApps() {
        viewModelScope.launch {
            try {
                val apps = appListProvider.getLaunchableApps()
                _installedApps.value = apps
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to load apps: ${e.message}"))
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // ─── Draft Schedule Management ───

    fun addAppToSchedule(app: InstalledApp) {
        viewModelScope.launch {
            if (commitmentState.value.isActive) {
                _uiEvent.emit(UiEvent.Error("Cannot modify schedules during active commitment"))
                return@launch
            }
            val schedule = AppSchedule(
                packageName = app.packageName,
                appName = app.appName,
                allowedWindows = emptyList()
            )
            repository.saveDraftSchedule(schedule)
            _uiEvent.emit(UiEvent.Message("${app.appName} added to restrictions"))
        }
    }

    fun removeAppFromSchedule(packageName: String) {
        viewModelScope.launch {
            if (commitmentState.value.isActive) {
                _uiEvent.emit(UiEvent.Error("Cannot modify schedules during active commitment"))
                return@launch
            }
            repository.removeDraftSchedule(packageName)
        }
    }

    fun startEditingSchedule(schedule: AppSchedule) {
        if (commitmentState.value.isActive) return
        _editingSchedule.value = schedule
    }

    fun stopEditingSchedule() {
        _editingSchedule.value = null
    }

    fun addTimeWindow(packageName: String, window: TimeWindow) {
        viewModelScope.launch {
            if (commitmentState.value.isActive) {
                _uiEvent.emit(UiEvent.Error("Cannot modify schedules during active commitment"))
                return@launch
            }
            val schedule = repository.getDraftSchedule(packageName) ?: return@launch
            val updatedSchedule = schedule.copy(
                allowedWindows = schedule.allowedWindows + window
            )
            val errors = updatedSchedule.validate()
            if (errors.isNotEmpty()) {
                _uiEvent.emit(UiEvent.Error(errors.first()))
                return@launch
            }
            repository.saveDraftSchedule(updatedSchedule)
            _editingSchedule.value = updatedSchedule
        }
    }

    fun removeTimeWindow(packageName: String, index: Int) {
        viewModelScope.launch {
            if (commitmentState.value.isActive) {
                _uiEvent.emit(UiEvent.Error("Cannot modify schedules during active commitment"))
                return@launch
            }
            val schedule = repository.getDraftSchedule(packageName) ?: return@launch
            if (index < 0 || index >= schedule.allowedWindows.size) return@launch
            val updatedSchedule = schedule.copy(
                allowedWindows = schedule.allowedWindows.toMutableList().apply { removeAt(index) }
            )
            repository.saveDraftSchedule(updatedSchedule)
            _editingSchedule.value = updatedSchedule
        }
    }

    fun updateTimeWindow(packageName: String, index: Int, window: TimeWindow) {
        viewModelScope.launch {
            if (commitmentState.value.isActive) {
                _uiEvent.emit(UiEvent.Error("Cannot modify schedules during active commitment"))
                return@launch
            }
            val schedule = repository.getDraftSchedule(packageName) ?: return@launch
            if (index < 0 || index >= schedule.allowedWindows.size) return@launch
            val updatedWindows = schedule.allowedWindows.toMutableList().apply {
                set(index, window)
            }
            val updatedSchedule = schedule.copy(allowedWindows = updatedWindows)
            val errors = updatedSchedule.validate()
            if (errors.isNotEmpty()) {
                _uiEvent.emit(UiEvent.Error(errors.first()))
                return@launch
            }
            repository.saveDraftSchedule(updatedSchedule)
            _editingSchedule.value = updatedSchedule
        }
    }

    // ─── Commitment ───

    fun commitSchedules() {
        viewModelScope.launch {
            val drafts = draftSchedules.value
            if (drafts.isEmpty()) {
                _uiEvent.emit(UiEvent.Error("No apps selected for restriction"))
                return@launch
            }

            // Validate all schedules
            for (schedule in drafts) {
                val errors = schedule.validate()
                if (errors.isNotEmpty()) {
                    _uiEvent.emit(UiEvent.Error("${schedule.appName}: ${errors.first()}"))
                    return@launch
                }
            }

            // Check permissions
            val perms = permissionManager.checkPermissions()
            if (!perms.allCriticalGranted) {
                _uiEvent.emit(UiEvent.Error("Required permissions not granted. Please check Settings."))
                return@launch
            }

            try {
                repository.commitSchedules(
                    schedules = drafts,
                    currentTimeMillis = System.currentTimeMillis(),
                    currentElapsedRealtime = SystemClock.elapsedRealtime()
                )

                // Start enforcement
                EnforcementService.start(getApplication())
                _uiEvent.emit(UiEvent.CommitmentCreated)
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to commit: ${e.message}"))
            }
        }
    }

    // ─── Permissions ───

    fun refreshPermissions() {
        _permissionStatus.value = permissionManager.checkPermissions()
    }

    fun getPermissionManager(): PermissionManager = permissionManager

    // ─── Periodic Updates ───

    private fun startPeriodicUpdates() {
        viewModelScope.launch {
            while (true) {
                updateRemainingTime()
                updateAppStatuses()
                refreshPermissions()
                delay(1000) // Update every second for countdown
            }
        }
    }

    private fun updateRemainingTime() {
        val state = commitmentState.value
        if (state.isActive) {
            _remainingTime.value = state.remainingTimeMillis(
                System.currentTimeMillis(),
                SystemClock.elapsedRealtime()
            )

            // Auto-expire if needed
            if (_remainingTime.value <= 0) {
                viewModelScope.launch {
                    try {
                        repository.clearExpiredCommitment(
                            System.currentTimeMillis(),
                            SystemClock.elapsedRealtime()
                        )
                    } catch (_: Exception) {}
                }
            }
        } else {
            _remainingTime.value = 0
        }
    }

    private fun updateAppStatuses() {
        val state = commitmentState.value
        if (state.isActive && state.committedSchedules.isNotEmpty()) {
            _appStatuses.value = evaluator.getAllAppStatuses(
                LocalDateTime.now(),
                state.committedSchedules
            )
        } else {
            _appStatuses.value = emptyMap()
        }
    }

    /**
     * Ensures enforcement is running if commitment is active.
     */
    fun ensureEnforcementRunning() {
        val state = commitmentState.value
        if (state.isActive && _remainingTime.value > 0) {
            val perms = permissionManager.checkPermissions()
            if (perms.allCriticalGranted) {
                EnforcementService.start(getApplication())
            }
        }
    }
}

sealed class UiEvent {
    data class Error(val message: String) : UiEvent()
    data class Message(val message: String) : UiEvent()
    data object CommitmentCreated : UiEvent()
}
