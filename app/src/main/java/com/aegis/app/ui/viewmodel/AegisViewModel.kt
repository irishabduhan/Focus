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
import com.aegis.app.domain.model.RestrictionMode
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
    private val authRepo = app.authRepository
    private val approverRepo = app.approverRepository
    private val unlockRepo = app.unlockRequestRepository
    private val motivationalRepo = app.motivationalRepository

    // ─── Motivational Wallpapers & Quotes State ───
    val isMotivationalWallpapersEnabled = motivationalRepo.isWallpapersEnabled
    val motivationalWallpapers = motivationalRepo.wallpapers

    // ─── Authentication & User Profile ───
    private val _currentUserProfile = MutableStateFlow<com.aegis.app.domain.model.UserProfile?>(null)
    val currentUserProfile: StateFlow<com.aegis.app.domain.model.UserProfile?> = _currentUserProfile.asStateFlow()

    private val _isUserLoggedIn = MutableStateFlow(authRepo.currentUser != null)
    val isUserLoggedIn: StateFlow<Boolean> = _isUserLoggedIn.asStateFlow()

    // ─── Approvers State ───
    private val _trustedApprovers = MutableStateFlow<List<com.aegis.app.domain.model.TrustedApprover>>(emptyList())
    val trustedApprovers: StateFlow<List<com.aegis.app.domain.model.TrustedApprover>> = _trustedApprovers.asStateFlow()

    // ─── Owner Unlock Requests ───
    private val _ownerUnlockRequests = MutableStateFlow<List<com.aegis.app.domain.model.UnlockRequest>>(emptyList())
    val ownerUnlockRequests: StateFlow<List<com.aegis.app.domain.model.UnlockRequest>> = _ownerUnlockRequests.asStateFlow()

    // ─── Approver Pending Requests ───
    private val _approverPendingRequests = MutableStateFlow<List<com.aegis.app.domain.model.UnlockRequest>>(emptyList())
    val approverPendingRequests: StateFlow<List<com.aegis.app.domain.model.UnlockRequest>> = _approverPendingRequests.asStateFlow()

    // ─── Temporary Authorization Active Status ───
    val activeTemporaryAuthorization = repository.getTemporaryAuthorization()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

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

    val accessCycles: StateFlow<Map<String, com.aegis.app.domain.model.AppAccessCycle>> = repository.getAllAccessCyclesMap()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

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
        observeAuthState()
    }

    private fun observeAuthState() {
        viewModelScope.launch {
            authRepo.getAuthState().collectLatest { firebaseUser ->
                _isUserLoggedIn.value = firebaseUser != null
                if (firebaseUser != null) {
                    val profile = authRepo.getUserProfile(firebaseUser.uid)
                    _currentUserProfile.value = profile
                    observeApprovers(firebaseUser.uid)
                    observeUnlockRequests(firebaseUser.uid)
                } else {
                    _currentUserProfile.value = null
                    _trustedApprovers.value = emptyList()
                    _ownerUnlockRequests.value = emptyList()
                    _approverPendingRequests.value = emptyList()
                }
            }
        }
    }

    private fun observeApprovers(uid: String) {
        viewModelScope.launch {
            approverRepo.getApproversFlow(uid).collectLatest { list ->
                _trustedApprovers.value = list
            }
        }
    }

    private fun observeUnlockRequests(uid: String) {
        viewModelScope.launch {
            unlockRepo.getOwnerRequestsFlow(uid).collectLatest { requests ->
                _ownerUnlockRequests.value = requests
                // If there is an approved request, ensure local authorization is synced
                requests.firstOrNull { it.status == com.aegis.app.domain.model.UnlockRequestStatus.APPROVED }?.let { approvedReq ->
                    unlockRepo.syncApprovedAuthorizationToLocal(approvedReq)
                }
            }
        }

        viewModelScope.launch {
            unlockRepo.getApproverPendingRequestsFlow(uid).collectLatest { requests ->
                _approverPendingRequests.value = requests
            }
        }
    }

    // ─── Auth Methods ───
    fun register(
        email: String,
        pass: String,
        userId: String,
        displayName: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val result = authRepo.register(email, pass, userId, displayName)
            result.onSuccess {
                _currentUserProfile.value = it
                _uiEvent.emit(UiEvent.Message("Welcome to Ekagra, @${it.publicUserId}!"))
                onSuccess()
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Registration failed"))
            }
        }
    }

    fun signIn(email: String, pass: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = authRepo.signIn(email, pass)
            result.onSuccess {
                _currentUserProfile.value = it
                _uiEvent.emit(UiEvent.Message("Signed in successfully"))
                onSuccess()
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Sign in failed"))
            }
        }
    }

    fun signInWithGoogleIdToken(idToken: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = authRepo.signInWithGoogleIdToken(idToken)
            result.onSuccess {
                _currentUserProfile.value = it
                _uiEvent.emit(UiEvent.Message("Welcome to Ekagra, @${it.publicUserId}!"))
                onSuccess()
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Google Sign-In failed"))
            }
        }
    }

    fun signInWithGoogleAccountInfo(email: String, displayName: String, googleId: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = authRepo.signInWithGoogleAccountInfo(email, displayName, googleId)
            result.onSuccess {
                _currentUserProfile.value = it
                _uiEvent.emit(UiEvent.Message("Welcome to Ekagra, @${it.publicUserId}!"))
                onSuccess()
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Google Sign-In failed"))
            }
        }
    }

    fun signOut(onSuccess: () -> Unit) {
        authRepo.signOut()
        _currentUserProfile.value = null
        onSuccess()
    }

    suspend fun checkUserId(userId: String) = authRepo.checkUserIdAvailability(userId)

    suspend fun searchUser(userId: String) = authRepo.searchUserByPublicId(userId)

    // ─── Approver Management Methods ───
    fun assignApprover(slot: com.aegis.app.domain.model.ApproverSlot, approver: com.aegis.app.domain.model.UserProfile) {
        val user = _currentUserProfile.value ?: return
        viewModelScope.launch {
            val res = approverRepo.assignApprover(user.uid, slot, approver)
            res.onSuccess {
                _uiEvent.emit(UiEvent.Message("${slot.displayName} assigned to @${approver.publicUserId}"))
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Failed to assign approver"))
            }
        }
    }

    fun createInvitation(slot: com.aegis.app.domain.model.ApproverSlot, onCreated: (String) -> Unit) {
        val user = _currentUserProfile.value ?: return
        viewModelScope.launch {
            val res = approverRepo.createInvitation(user, slot)
            res.onSuccess { code ->
                onCreated(code)
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Failed to generate invitation"))
            }
        }
    }

    fun acceptInvitation(code: String, onSuccess: () -> Unit) {
        val user = _currentUserProfile.value ?: return
        viewModelScope.launch {
            val res = approverRepo.acceptInvitation(code, user)
            res.onSuccess {
                _uiEvent.emit(UiEvent.Message("You are now a trusted approver!"))
                onSuccess()
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Failed to accept invitation"))
            }
        }
    }

    fun revokeApprover(slot: com.aegis.app.domain.model.ApproverSlot) {
        val user = _currentUserProfile.value ?: return
        viewModelScope.launch {
            val res = approverRepo.revokeApprover(user.uid, slot)
            res.onSuccess {
                _uiEvent.emit(UiEvent.Message("${slot.displayName} revoked"))
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Failed to revoke approver"))
            }
        }
    }

    // ─── Unlock Request Methods ───
    fun request30MinuteUnlock(selectedPackages: List<String>, selectedNames: List<String>, onSuccess: () -> Unit) {
        val user = _currentUserProfile.value ?: return
        val connectedApprovers = _trustedApprovers.value.filter { it.status == com.aegis.app.domain.model.ApproverStatus.CONNECTED }
        if (connectedApprovers.size < 2) {
            viewModelScope.launch {
                _uiEvent.emit(UiEvent.Error("You must have exactly 2 trusted approvers connected to request an unlock."))
            }
            return
        }

        val approverUids = connectedApprovers.mapNotNull { it.approverUid }
        viewModelScope.launch {
            val res = unlockRepo.createUnlockRequest(user, selectedPackages, selectedNames, approverUids)
            res.onSuccess {
                _uiEvent.emit(UiEvent.Message("Unlock request sent to both approvers!"))
                onSuccess()
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Failed to create unlock request"))
            }
        }
    }

    fun submitApproverDecision(
        requestId: String,
        decision: com.aegis.app.domain.model.ApproverDecision,
        reason: String? = null
    ) {
        val user = _currentUserProfile.value ?: return
        viewModelScope.launch {
            val res = unlockRepo.submitDecision(requestId, user, decision, reason)
            res.onSuccess { status ->
                val msg = when (status) {
                    com.aegis.app.domain.model.UnlockRequestStatus.APPROVED -> "Request fully approved! 30-minute unlock active."
                    com.aegis.app.domain.model.UnlockRequestStatus.ONE_APPROVAL_RECEIVED -> "Your approval recorded. Awaiting 2nd approver."
                    com.aegis.app.domain.model.UnlockRequestStatus.REJECTED -> "Request rejected."
                    else -> "Decision saved."
                }
                _uiEvent.emit(UiEvent.Message(msg))
            }.onFailure {
                _uiEvent.emit(UiEvent.Error(it.message ?: "Failed to submit decision"))
            }
        }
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
            val committed = repository.getCommittedSchedule(app.packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Message("${app.appName} is already committed to restrictions"))
                return@launch
            }
            val existing = repository.getDraftSchedule(app.packageName)
            if (existing != null) {
                _uiEvent.emit(UiEvent.Message("${app.appName} is already selected"))
                return@launch
            }
            val schedule = AppSchedule(
                packageName = app.packageName,
                appName = app.appName,
                allowedWindows = emptyList()
            )
            repository.saveDraftSchedule(schedule)
            android.util.Log.d("AegisViewModel", "Added app to restrictions: ${app.packageName} (${app.appName})")
            _uiEvent.emit(UiEvent.Message("${app.appName} added to restrictions"))
            ensureEnforcementRunning()
        }
    }

    fun removeAppFromSchedule(packageName: String) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot remove app during active commitment"))
                return@launch
            }
            repository.removeDraftSchedule(packageName)
        }
    }

    fun startEditingSchedule(schedule: AppSchedule) {
        _editingSchedule.value = schedule
    }

    fun stopEditingSchedule() {
        _editingSchedule.value = null
    }

    fun addTimeWindow(packageName: String, window: TimeWindow) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify time windows for an app with active commitment"))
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
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify time windows for an app with active commitment"))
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
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify time windows for an app with active commitment"))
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
        val allSchedules = (state.committedSchedules + draftSchedules.value).distinctBy { it.packageName }
        if (allSchedules.isNotEmpty()) {
            _appStatuses.value = evaluator.getAllAppStatuses(
                currentDateTime = LocalDateTime.now(),
                committedSchedules = allSchedules,
                temporaryAuthorization = activeTemporaryAuthorization.value,
                accessCycles = accessCycles.value,
                currentTimeMillis = System.currentTimeMillis(),
                currentElapsedRealtime = SystemClock.elapsedRealtime()
            )
        } else {
            _appStatuses.value = emptyMap()
        }
    }

    /**
     * Toggles On-Demand Access Cycle mode for a specific app package.
     */
    fun toggleAccessCycle(packageName: String, isEnabled: Boolean) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify settings for an app during active commitment"))
                return@launch
            }
            try {
                repository.setAccessCycleEnabled(packageName, isEnabled)
                val statusText = if (isEnabled) "enabled" else "disabled"
                _uiEvent.emit(UiEvent.Message("On-Demand Access $statusText"))
                if (isEnabled) {
                    ensureEnforcementRunning()
                }
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to update access cycle: ${e.message}"))
            }
        }
    }

    /**
     * Updates the restriction mode for a package (Mode A vs Mode B).
     */
    fun setRestrictionMode(packageName: String, mode: RestrictionMode) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify restriction mode for an app during active commitment"))
                return@launch
            }
            try {
                repository.setRestrictionMode(packageName, mode)
                _uiEvent.emit(UiEvent.Message("Switched to ${mode.displayName}"))
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to update restriction mode: ${e.message}"))
            }
        }
    }

    /**
     * Sets Mode A durations: X (Wait/Block) and Y (Access/Allow).
     */
    fun setModeADurations(packageName: String, blockMinutes: Int, allowMinutes: Int) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify durations for an app during active commitment"))
                return@launch
            }
            try {
                repository.setModeADurations(packageName, blockMinutes, allowMinutes)
                _uiEvent.emit(UiEvent.Message("Mode A updated: $blockMinutes min wait / $allowMinutes min access"))
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to update Mode A durations: ${e.message}"))
            }
        }
    }

    /**
     * Sets Mode B durations: X (Usage/Allow) and Y (Cooldown/Block).
     */
    fun setModeBDurations(packageName: String, allowMinutes: Int, blockMinutes: Int) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify durations for an app during active commitment"))
                return@launch
            }
            try {
                repository.setModeBDurations(packageName, allowMinutes, blockMinutes)
                _uiEvent.emit(UiEvent.Message("Mode B updated: $allowMinutes min access / $blockMinutes min cooldown"))
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to update Mode B durations: ${e.message}"))
            }
        }
    }

    /**
     * Sets independent X (allowed) and Y (blocked/cooldown) durations in minutes.
     */
    fun setAccessCycleDurations(packageName: String, allowedMinutes: Int, blockedMinutes: Int) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify durations for an app during active commitment"))
                return@launch
            }
            try {
                repository.setAccessCycleDurations(packageName, allowedMinutes, blockedMinutes)
                _uiEvent.emit(UiEvent.Message("Configured: $allowedMinutes min allowed / $blockedMinutes min cooldown"))
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to update cycle durations: ${e.message}"))
            }
        }
    }

    /**
     * Sets allowed duration X in minutes.
     */
    fun setAllowedDuration(packageName: String, allowedMinutes: Int) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify duration for an app during active commitment"))
                return@launch
            }
            try {
                repository.setAllowedDuration(packageName, allowedMinutes)
                _uiEvent.emit(UiEvent.Message("Allowed duration set to $allowedMinutes min"))
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to update allowed duration: ${e.message}"))
            }
        }
    }

    /**
     * Sets blocked/cooldown duration Y in minutes.
     */
    fun setBlockedDuration(packageName: String, blockedMinutes: Int) {
        viewModelScope.launch {
            val committed = repository.getCommittedSchedule(packageName)
            if (committed != null && committed.isCommitted()) {
                _uiEvent.emit(UiEvent.Error("Cannot modify duration for an app during active commitment"))
                return@launch
            }
            try {
                repository.setBlockedDuration(packageName, blockedMinutes)
                _uiEvent.emit(UiEvent.Message("Cooldown duration set to $blockedMinutes min"))
            } catch (e: Exception) {
                _uiEvent.emit(UiEvent.Error("Failed to update cooldown duration: ${e.message}"))
            }
        }
    }

    /**
     * Sets duration for both phases (legacy).
     */
    fun setAccessCycleDuration(packageName: String, durationMinutes: Int) {
        setAccessCycleDurations(packageName, durationMinutes, durationMinutes)
    }

    /**
     * Ensures enforcement is running if commitment is active, draft schedules exist, or an access cycle is enabled.
     */
    fun ensureEnforcementRunning() {
        val state = commitmentState.value
        val hasActiveCommitment = state.isActive && _remainingTime.value > 0
        val hasDraftSchedules = draftSchedules.value.isNotEmpty()
        val hasActiveCycle = accessCycles.value.values.any { it.isEnabled }
        if (hasActiveCommitment || hasDraftSchedules || hasActiveCycle) {
            val perms = permissionManager.checkPermissions()
            if (perms.allCriticalGranted) {
                EnforcementService.start(getApplication())
            }
        }
    }

    // ─── Motivational Wallpapers & Quotes Methods ───
    fun toggleMotivationalWallpapers(enabled: Boolean) {
        motivationalRepo.setWallpapersEnabled(enabled)
        val status = if (enabled) "enabled" else "disabled"
        viewModelScope.launch {
            _uiEvent.emit(UiEvent.Message("Motivational wallpapers $status"))
        }
    }

    fun addCustomMotivationalWallpaper(quote: String, author: String = "My Note", category: String = "Personal") {
        if (quote.isBlank()) return
        motivationalRepo.addCustomWallpaper(quote, author, category)
        viewModelScope.launch {
            _uiEvent.emit(UiEvent.Message("Motivational quote added!"))
        }
    }

    fun deleteCustomMotivationalWallpaper(id: String) {
        motivationalRepo.deleteCustomWallpaper(id)
        viewModelScope.launch {
            _uiEvent.emit(UiEvent.Message("Custom quote removed"))
        }
    }

    fun getRandomMotivationalWallpaper(excludeId: String? = null) = motivationalRepo.getRandomWallpaper(excludeId)
}

sealed class UiEvent {
    data class Error(val message: String) : UiEvent()
    data class Message(val message: String) : UiEvent()
    data object CommitmentCreated : UiEvent()
}
