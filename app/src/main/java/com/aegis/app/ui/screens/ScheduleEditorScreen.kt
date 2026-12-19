package com.aegis.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.CycleAccessState
import com.aegis.app.domain.model.RestrictionMode
import com.aegis.app.domain.model.TimeWindow
import com.aegis.app.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorScreen(
    schedule: AppSchedule,
    accessCycle: com.aegis.app.domain.model.AppAccessCycle? = null,
    isCommitted: Boolean = schedule.isCommitted(),
    onToggleAccessCycle: (Boolean) -> Unit = {},
    onSelectRestrictionMode: (RestrictionMode) -> Unit = {},
    onUpdateModeADurations: (Int, Int) -> Unit = { _, _ -> },
    onUpdateModeBDurations: (Int, Int) -> Unit = { _, _ -> },
    onUpdateAllowedDuration: (Int) -> Unit = {},
    onUpdateBlockedDuration: (Int) -> Unit = {},
    onUpdateCycleDuration: (Int) -> Unit = {},
    onAddWindow: (TimeWindow) -> Unit,
    onRemoveWindow: (Int) -> Unit,
    onUpdateWindow: (Int, TimeWindow) -> Unit,
    onNavigateBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingWindowIndex by remember { mutableIntStateOf(-1) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (isCommitted) "Committed Schedule" else "Edit Schedule", style = MaterialTheme.typography.titleLarge)
                        Text(
                            schedule.appName,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkBackground)
            )
        },
        containerColor = DarkBackground,
        floatingActionButton = {
            if (!isCommitted) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = AegisPurple,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Filled.Add, "Add time window")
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
            contentPadding = PaddingValues(bottom = 80.dp, top = 8.dp)
        ) {
            if (isCommitted) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = AegisPurple.copy(alpha = 0.15f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Lock, null, tint = AegisPurpleLight, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Active 7-Day Commitment",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AegisPurpleLight
                                )
                                Text(
                                    "Settings for this app are locked until its commitment expires.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
            // On-Demand Access Cycle Card
            item {
                AccessCycleCard(
                    appName = schedule.appName,
                    accessCycle = accessCycle,
                    onToggle = onToggleAccessCycle,
                    onSelectMode = onSelectRestrictionMode,
                    onUpdateModeADurations = onUpdateModeADurations,
                    onUpdateModeBDurations = onUpdateModeBDurations,
                    onUpdateAllowedDuration = onUpdateAllowedDuration,
                    onUpdateBlockedDuration = onUpdateBlockedDuration,
                    onUpdateDuration = onUpdateCycleDuration
                )
            }

            // Info card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = InfoBlue.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            null,
                            tint = InfoBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Add time windows when ${schedule.appName} should be ALLOWED. " +
                            "Outside these windows, the app will be blocked. " +
                            "No windows = always blocked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InfoBlue.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Section header
            item {
                Text(
                    "Allowed Time Windows (${schedule.allowedWindows.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            if (schedule.allowedWindows.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Outlined.Schedule,
                                null,
                                tint = TextDisabled,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "No time windows",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextSecondary
                            )
                            Text(
                                "This app will be blocked at all times",
                                style = MaterialTheme.typography.bodySmall,
                                color = BlockedRed.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }

            // Time window cards
            itemsIndexed(schedule.allowedWindows) { index, window ->
                TimeWindowCard(
                    window = window,
                    index = index,
                    onEdit = { editingWindowIndex = index },
                    onRemove = { onRemoveWindow(index) }
                )
            }

            // Weekly preview
            if (schedule.allowedWindows.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Weekly Preview",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                item {
                    WeeklyPreview(schedule.allowedWindows)
                }
            }
        }
    }

    // Add window dialog
    if (showAddDialog) {
        TimeWindowDialog(
            title = "Add Allowed Window",
            initialWindow = null,
            onConfirm = { window ->
                onAddWindow(window)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    // Edit window dialog
    if (editingWindowIndex >= 0 && editingWindowIndex < schedule.allowedWindows.size) {
        TimeWindowDialog(
            title = "Edit Allowed Window",
            initialWindow = schedule.allowedWindows[editingWindowIndex],
            onConfirm = { window ->
                onUpdateWindow(editingWindowIndex, window)
                editingWindowIndex = -1
            },
            onDismiss = { editingWindowIndex = -1 }
        )
    }
}

@Composable
fun TimeWindowCard(
    window: TimeWindow,
    index: Int,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AllowedGreen.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${index + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        color = AllowedGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${window.startTime} – ${window.endTime}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (window.isOvernight) {
                        Text(
                            "Overnight window",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, "Edit", tint = TextSecondary)
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Outlined.Delete, "Remove", tint = BlockedRed.copy(alpha = 0.7f))
                }
            }

            Spacer(Modifier.height(8.dp))

            // Day chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DayOfWeek.entries.forEach { day ->
                    val isActive = day in window.daysOfWeek
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActive) AegisPurple.copy(alpha = 0.2f)
                                else Color.Transparent
                            )
                            .border(
                                width = 1.dp,
                                color = if (isActive) AegisPurple else TextDisabled.copy(alpha = 0.3f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            day.name.take(1),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) AegisPurple else TextDisabled,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeWindowDialog(
    title: String,
    initialWindow: TimeWindow?,
    onConfirm: (TimeWindow) -> Unit,
    onDismiss: () -> Unit
) {
    var startHour by remember { mutableIntStateOf(initialWindow?.startTime?.hour ?: 22) }
    var startMinute by remember { mutableIntStateOf(initialWindow?.startTime?.minute ?: 0) }
    var endHour by remember { mutableIntStateOf(initialWindow?.endTime?.hour ?: 23) }
    var endMinute by remember { mutableIntStateOf(initialWindow?.endTime?.minute ?: 0) }
    var selectedDays by remember {
        mutableStateOf(initialWindow?.daysOfWeek ?: DayOfWeek.entries.toSet())
    }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        containerColor = DarkSurface,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Start time
                Text("Start Time", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                OutlinedButton(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                ) {
                    Icon(Icons.Outlined.Schedule, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(String.format("%02d:%02d", startHour, startMinute))
                }

                // End time
                Text("End Time", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                OutlinedButton(
                    onClick = { showEndPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                ) {
                    Icon(Icons.Outlined.Schedule, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(String.format("%02d:%02d", endHour, endMinute))
                }

                // Overnight indicator
                val isOvernight = LocalTime.of(endHour, endMinute) <= LocalTime.of(startHour, startMinute) &&
                        LocalTime.of(endHour, endMinute) != LocalTime.of(startHour, startMinute)
                if (isOvernight) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = WarningAmber.copy(alpha = 0.1f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(modifier = Modifier.padding(8.dp)) {
                            Icon(Icons.Filled.NightsStay, null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Overnight window (crosses midnight)", style = MaterialTheme.typography.bodySmall, color = WarningAmber)
                        }
                    }
                }

                // Day selection
                Text("Days", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val isSelected = day in selectedDays
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedDays = if (isSelected) {
                                    selectedDays - day
                                } else {
                                    selectedDays + day
                                }
                            },
                            label = { Text(day.name.take(2), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AegisPurple.copy(alpha = 0.3f),
                                selectedLabelColor = AegisPurple
                            )
                        )
                    }
                }

                // Quick presets
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { selectedDays = DayOfWeek.entries.toSet() },
                        label = { Text("All", style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = {
                            selectedDays = setOf(
                                DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
                                DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                                DayOfWeek.FRIDAY
                            )
                        },
                        label = { Text("Weekdays", style = MaterialTheme.typography.labelSmall) }
                    )
                    AssistChip(
                        onClick = {
                            selectedDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                        },
                        label = { Text("Weekends", style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val window = TimeWindow(
                        startTime = LocalTime.of(startHour, startMinute),
                        endTime = LocalTime.of(endHour, endMinute),
                        daysOfWeek = selectedDays
                    )
                    val errors = window.validate()
                    if (errors.isEmpty()) {
                        onConfirm(window)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = AegisPurple),
                enabled = selectedDays.isNotEmpty()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    // Time pickers
    if (showStartPicker) {
        TimePickerDialog(
            initialHour = startHour,
            initialMinute = startMinute,
            onConfirm = { h, m ->
                startHour = h
                startMinute = m
                showStartPicker = false
            },
            onDismiss = { showStartPicker = false }
        )
    }

    if (showEndPicker) {
        TimePickerDialog(
            initialHour = endHour,
            initialMinute = endMinute,
            onConfirm = { h, m ->
                endHour = h
                endMinute = m
                showEndPicker = false
            },
            onDismiss = { showEndPicker = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        text = {
            TimePicker(
                state = timePickerState,
                colors = TimePickerDefaults.colors(
                    clockDialColor = DarkSurfaceVariant,
                    selectorColor = AegisPurple,
                    timeSelectorSelectedContainerColor = AegisPurple.copy(alpha = 0.2f),
                    timeSelectorSelectedContentColor = AegisPurple
                )
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                colors = ButtonDefaults.buttonColors(containerColor = AegisPurple)
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun WeeklyPreview(windows: List<TimeWindow>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            DayOfWeek.entries.forEach { day ->
                val dayWindows = windows.filter { day in it.daysOfWeek }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        day.name.take(3),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        modifier = Modifier.width(40.dp)
                    )
                    if (dayWindows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(BlockedRed.copy(alpha = 0.15f))
                        )
                    } else {
                        // Simple bar representation
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(DarkSurfaceVariant)
                        ) {
                            dayWindows.forEach { window ->
                                val startFraction = (window.startTime.hour * 60 + window.startTime.minute) / (24f * 60)
                                val endFraction = (window.endTime.hour * 60 + window.endTime.minute) / (24f * 60)

                                if (window.isOvernight) {
                                    // Draw two segments
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(1f - startFraction)
                                            .offset(x = (startFraction * 200).dp) // Approximation
                                            .background(AllowedGreen.copy(alpha = 0.4f))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth((endFraction - startFraction).coerceAtLeast(0.02f))
                                            .offset(x = (startFraction * 200).dp)
                                            .background(AllowedGreen.copy(alpha = 0.4f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0:00", style = MaterialTheme.typography.labelSmall, color = TextDisabled)
                Text("12:00", style = MaterialTheme.typography.labelSmall, color = TextDisabled)
                Text("24:00", style = MaterialTheme.typography.labelSmall, color = TextDisabled)
            }

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AllowedGreen.copy(alpha = 0.4f))
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Allowed", style = MaterialTheme.typography.labelSmall, color = TextDisabled)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(BlockedRed.copy(alpha = 0.15f))
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Blocked", style = MaterialTheme.typography.labelSmall, color = TextDisabled)
                }
            }
        }
    }
}

@Composable
fun AccessCycleCard(
    appName: String,
    accessCycle: com.aegis.app.domain.model.AppAccessCycle?,
    onToggle: (Boolean) -> Unit,
    onSelectMode: (RestrictionMode) -> Unit = {},
    onUpdateModeADurations: (Int, Int) -> Unit = { _, _ -> },
    onUpdateModeBDurations: (Int, Int) -> Unit = { _, _ -> },
    onUpdateAllowedDuration: (Int) -> Unit = {},
    onUpdateBlockedDuration: (Int) -> Unit = {},
    onUpdateDuration: (Int) -> Unit = {}
) {
    val isEnabled = accessCycle?.isEnabled == true
    val activeMode = accessCycle?.restrictionMode ?: RestrictionMode.MODE_B_USE_FIRST

    var modeABlock by remember(accessCycle?.modeABlockMinutes) {
        mutableIntStateOf(accessCycle?.modeABlockMinutes ?: 5)
    }
    var modeAAllow by remember(accessCycle?.modeAAllowMinutes) {
        mutableIntStateOf(accessCycle?.modeAAllowMinutes ?: 5)
    }
    var modeBAllow by remember(accessCycle?.modeBAllowMinutes) {
        mutableIntStateOf(accessCycle?.modeBAllowMinutes ?: 2)
    }
    var modeBBlock by remember(accessCycle?.modeBBlockMinutes) {
        mutableIntStateOf(accessCycle?.modeBBlockMinutes ?: 5)
    }

    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var currentElapsed by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }

    // Live ticker for countdown display while cycle is active
    LaunchedEffect(isEnabled, accessCycle?.currentState) {
        while (isEnabled) {
            currentTime = System.currentTimeMillis()
            currentElapsed = android.os.SystemClock.elapsedRealtime()
            kotlinx.coroutines.delay(1000)
        }
    }

    val isCooldownActive = accessCycle?.isCooldownActive(currentTime, currentElapsed) == true
    val isAllowedActive = accessCycle?.isAllowedPhaseActive(currentTime, currentElapsed) == true
    val cooldownRemainingSec = if (isCooldownActive) accessCycle?.cooldownRemainingSeconds(currentTime, currentElapsed) ?: 0L else 0L
    val allowedRemainingSec = if (isAllowedActive) accessCycle?.allowedRemainingSeconds(currentTime, currentElapsed) ?: 0L else 0L

    val cycleState = accessCycle?.normalizedState() ?: CycleAccessState.DISABLED

    val statusColor = when {
        !isEnabled -> TextDisabled
        isAllowedActive -> AllowedGreen
        isCooldownActive -> BlockedRed
        cycleState == CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT -> WarningAmber
        cycleState == CycleAccessState.READY_TO_USE -> AegisPurple
        else -> AegisPurple
    }

    val statusText = when {
        !isEnabled -> "Cycle Disabled"
        isAllowedActive -> {
            val min = allowedRemainingSec / 60
            val sec = allowedRemainingSec % 60
            String.format("In-Use Window: %02d:%02d remaining", min, sec)
        }
        isCooldownActive -> {
            val min = cooldownRemainingSec / 60
            val sec = cooldownRemainingSec % 60
            if (activeMode == RestrictionMode.MODE_A_BLOCK_FIRST) {
                String.format("Wait Before Access: %02d:%02d remaining", min, sec)
            } else {
                String.format("Cooldown Active: %02d:%02d remaining", min, sec)
            }
        }
        cycleState == CycleAccessState.COOLDOWN_COMPLETE_WAITING_FOR_ATTEMPT -> "Cooldown Complete (Waiting for next launch)"
        else -> {
            if (activeMode == RestrictionMode.MODE_A_BLOCK_FIRST) {
                "Ready (Launch triggers ${modeABlock}m wait)"
            } else {
                "Ready to Use (${modeBAllow}m access on launch)"
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isEnabled) DarkSurfaceElevated else DarkSurface
        ),
        border = when {
            isAllowedActive -> androidx.compose.foundation.BorderStroke(1.dp, AllowedGreen.copy(alpha = 0.5f))
            isCooldownActive -> androidx.compose.foundation.BorderStroke(1.dp, BlockedRed.copy(alpha = 0.5f))
            else -> null
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header: Title & Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Autorenew,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "On-Demand Restriction Modes",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = AegisPurple
                    )
                )
            }

            if (isEnabled) {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = DarkSurfaceVariant)
                Spacer(Modifier.height(16.dp))

                Text(
                    "Restriction Mode",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Select one mode for this app. Both modes operate with independent timing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(Modifier.height(12.dp))

                // ─── Mode A Option Card ───
                RestrictionModeCard(
                    title = "Mode A — Block First",
                    shortExplanation = "Wait before using the app; access is granted after the initial block.",
                    transitionExplanation = "Mode A automatically transitions to its allowed phase when the wait period ends.",
                    isSelected = activeMode == RestrictionMode.MODE_A_BLOCK_FIRST,
                    badgeText = "Wait Before Use",
                    badgeColor = WarningAmber,
                    onSelect = {
                        onSelectMode(RestrictionMode.MODE_A_BLOCK_FIRST)
                    },
                    timeline = {
                        ModeATimeline(blockMinutes = modeABlock, allowMinutes = modeAAllow)
                    },
                    durationControls = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            DurationStepper(
                                label = "Wait Duration (X)",
                                description = "How long access is blocked after opening the app.",
                                valueMinutes = modeABlock,
                                color = BlockedRed,
                                presets = listOf(1, 2, 5, 10, 15, 30),
                                onValueChange = { newBlock ->
                                    modeABlock = newBlock
                                    onUpdateModeADurations(newBlock, modeAAllow)
                                }
                            )

                            DurationStepper(
                                label = "Access Duration (Y)",
                                description = "How long the app remains accessible after the wait period ends.",
                                valueMinutes = modeAAllow,
                                color = AllowedGreen,
                                presets = listOf(1, 2, 5, 10, 15, 30),
                                onValueChange = { newAllow ->
                                    modeAAllow = newAllow
                                    onUpdateModeADurations(modeABlock, newAllow)
                                }
                            )
                        }
                    },
                    exampleText = "Example: When you open $appName, it is blocked for $modeABlock minutes. After $modeABlock minutes, access is granted automatically for $modeAAllow minutes. When $modeAAllow minutes expire, the app is blocked again."
                )

                Spacer(Modifier.height(16.dp))

                // ─── Mode B Option Card ───
                RestrictionModeCard(
                    title = "Mode B — Use First",
                    shortExplanation = "Use the app immediately; access is blocked afterward until the cooldown ends and you try again.",
                    transitionExplanation = "Mode B requires a new user attempt after the cooldown ends; it does not automatically unlock.",
                    isSelected = activeMode == RestrictionMode.MODE_B_USE_FIRST,
                    badgeText = "Immediate Use",
                    badgeColor = AegisPurpleLight,
                    onSelect = {
                        onSelectMode(RestrictionMode.MODE_B_USE_FIRST)
                    },
                    timeline = {
                        ModeBTimeline(allowMinutes = modeBAllow, blockMinutes = modeBBlock)
                    },
                    durationControls = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            DurationStepper(
                                label = "Usage Duration (X)",
                                description = "How long the app can be used immediately upon launch.",
                                valueMinutes = modeBAllow,
                                color = AllowedGreen,
                                presets = listOf(1, 2, 5, 10, 15, 30),
                                onValueChange = { newAllow ->
                                    modeBAllow = newAllow
                                    onUpdateModeBDurations(newAllow, modeBBlock)
                                }
                            )

                            DurationStepper(
                                label = "Cooldown Duration (Y)",
                                description = "Mandatory waiting period after usage expires before access can be requested again.",
                                valueMinutes = modeBBlock,
                                color = BlockedRed,
                                presets = listOf(2, 5, 10, 15, 30, 60),
                                onValueChange = { newBlock ->
                                    modeBBlock = newBlock
                                    onUpdateModeBDurations(modeBAllow, newBlock)
                                }
                            )
                        }
                    },
                    exampleText = "Example: Open $appName immediately for $modeBAllow minutes. When $modeBAllow minutes expire, $appName is blocked for a mandatory $modeBBlock-minute cooldown. After $modeBBlock minutes, the app stays blocked until you try to open it again, restarting the cycle."
                )

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = DarkSurfaceVariant)
                Spacer(Modifier.height(12.dp))

                Text(
                    "Switching modes safely preserves active timing without granting accidental access. Durations and mode choices are saved independently per app.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextDisabled
                )
            }
        }
    }
}

@Composable
fun RestrictionModeCard(
    title: String,
    shortExplanation: String,
    transitionExplanation: String,
    isSelected: Boolean,
    badgeText: String,
    badgeColor: Color,
    onSelect: () -> Unit,
    timeline: @Composable () -> Unit,
    durationControls: @Composable () -> Unit,
    exampleText: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) AegisPurple.copy(alpha = 0.12f) else DarkSurfaceVariant.copy(alpha = 0.5f)
        ),
        border = if (isSelected) {
            androidx.compose.foundation.BorderStroke(2.dp, AegisPurple)
        } else {
            androidx.compose.foundation.BorderStroke(1.dp, DarkSurfaceVariant)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Title & Selection Radio
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    RadioButton(
                        selected = isSelected,
                        onClick = onSelect,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = AegisPurple,
                            unselectedColor = TextDisabled
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color.White else TextPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Short explanation
            Text(
                shortExplanation,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Spacer(Modifier.height(6.dp))

            // Transition behavior note
            Text(
                transitionExplanation,
                style = MaterialTheme.typography.bodySmall,
                color = if (isSelected) AegisPurpleLight else TextDisabled,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(14.dp))

            // Visual Timeline
            Text(
                "Sequence Timeline",
                style = MaterialTheme.typography.labelMedium,
                color = TextDisabled,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            timeline()

            Spacer(Modifier.height(16.dp))

            // Configurable durations
            durationControls()

            Spacer(Modifier.height(12.dp))

            // Realistic Example
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = DarkSurface.copy(alpha = 0.7f))
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = InfoBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        exampleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun ModeATimeline(blockMinutes: Int, allowMinutes: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DarkSurface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TimelineStepBadge("1. Launch Attempt", DarkSurfaceVariant, TextPrimary)
            Text("→", color = TextDisabled, fontWeight = FontWeight.Bold)
            TimelineStepBadge("2. Block: ${blockMinutes}m", BlockedRed.copy(alpha = 0.25f), BlockedRed)
            Text("→", color = TextDisabled, fontWeight = FontWeight.Bold)
            TimelineStepBadge("3. Allow: ${allowMinutes}m", AllowedGreen.copy(alpha = 0.25f), AllowedGreen)
            Text("→", color = TextDisabled, fontWeight = FontWeight.Bold)
            TimelineStepBadge("4. Blocked", BlockedRed.copy(alpha = 0.15f), TextDisabled)
        }
        Text(
            "Auto-transitions: Wait completes → app immediately unlocks for ${allowMinutes}m.",
            style = MaterialTheme.typography.labelSmall,
            color = AllowedGreen.copy(alpha = 0.9f)
        )
    }
}

@Composable
fun ModeBTimeline(allowMinutes: Int, blockMinutes: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DarkSurface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TimelineStepBadge("1. Launch Attempt", DarkSurfaceVariant, TextPrimary)
            Text("→", color = TextDisabled, fontWeight = FontWeight.Bold)
            TimelineStepBadge("2. Allow: ${allowMinutes}m", AllowedGreen.copy(alpha = 0.25f), AllowedGreen)
            Text("→", color = TextDisabled, fontWeight = FontWeight.Bold)
            TimelineStepBadge("3. Cooldown: ${blockMinutes}m", BlockedRed.copy(alpha = 0.25f), BlockedRed)
            Text("→", color = TextDisabled, fontWeight = FontWeight.Bold)
            TimelineStepBadge("4. Next Attempt", AegisPurple.copy(alpha = 0.25f), AegisPurpleLight)
        }
        Text(
            "Requires next attempt: Cooldown finishes → stays blocked until you tap to open again.",
            style = MaterialTheme.typography.labelSmall,
            color = WarningAmber.copy(alpha = 0.9f)
        )
    }
}

@Composable
fun TimelineStepBadge(text: String, containerColor: Color, contentColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp
        )
    }
}

@Composable
fun DurationStepper(
    label: String,
    description: String,
    valueMinutes: Int,
    color: Color,
    presets: List<Int>,
    onValueChange: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextDisabled
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { if (valueMinutes > 1) onValueChange(valueMinutes - 1) },
                    enabled = valueMinutes > 1
                ) {
                    Icon(
                        Icons.Filled.RemoveCircleOutline,
                        contentDescription = "Decrease",
                        tint = if (valueMinutes > 1) TextPrimary else TextDisabled
                    )
                }

                Text(
                    text = "${valueMinutes}m",
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                IconButton(
                    onClick = { if (valueMinutes < 1440) onValueChange(valueMinutes + 1) },
                    enabled = valueMinutes < 1440
                ) {
                    Icon(
                        Icons.Filled.AddCircleOutline,
                        contentDescription = "Increase",
                        tint = if (valueMinutes < 1440) TextPrimary else TextDisabled
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Preset chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                val isSelected = valueMinutes == preset
                FilterChip(
                    selected = isSelected,
                    onClick = { onValueChange(preset) },
                    label = { Text("${preset}m") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = color,
                        selectedLabelColor = Color.White,
                        containerColor = DarkSurfaceVariant,
                        labelColor = TextSecondary
                    )
                )
            }
        }
    }
}

