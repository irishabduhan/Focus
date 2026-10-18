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
import com.aegis.app.domain.model.AppSchedule
import com.aegis.app.domain.model.TimeWindow
import com.aegis.app.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorScreen(
    schedule: AppSchedule,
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
                        Text("Edit Schedule", style = MaterialTheme.typography.titleLarge)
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
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = AegisPurple,
                contentColor = Color.White
            ) {
                Icon(Icons.Filled.Add, "Add time window")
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
