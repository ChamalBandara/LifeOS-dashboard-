package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.domain.LifeOsAnalyticsEngine
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.LifeOsUiState
import com.example.viewmodel.LifeOsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun DailyTasksScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val context = LocalContext.current
    var viewMode by remember { mutableStateOf("LIST") }
    var filterCat by remember { mutableStateOf("ALL") }
    var showAddTask by remember { mutableStateOf(false) }

    val filtered = remember(state.tasks, filterCat) {
        if (filterCat == "ALL") state.tasks else state.tasks.filter { it.category == filterCat }
    }
    val doneCount = state.tasks.count { it.status == "DONE" }
    val overdueCount = state.tasks.count { it.status != "DONE" && it.dueDateMs > 0L && it.dueDateMs < System.currentTimeMillis() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Daily Task Manager",
                subtitle = "$doneCount completed · ${state.tasks.size - doneCount} pending · $overdueCount overdue",
                actionLabel = "Add Task",
                onAction = { showAddTask = true }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = viewMode == "LIST", onClick = { viewMode = "LIST" }, label = { Text("List View") })
                    FilterChip(selected = viewMode == "KANBAN", onClick = { viewMode = "KANBAN" }, label = { Text("Kanban") })
                }
                Text("${if (state.tasks.isEmpty()) 0 else (doneCount * 100 / state.tasks.size)}% done", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf("ALL") + LifeOsConstants.TASK_CATEGORIES).forEach { cat ->
                    FilterChip(selected = filterCat == cat, onClick = { filterCat = cat }, label = { Text(cat, style = MaterialTheme.typography.labelSmall) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.TaskAlt,
                    title = "Organize Your Day",
                    description = "Create tasks with priorities, categories, recurrence, and one-tap Google Calendar export.",
                    actionLabel = "Create First Task",
                    onAction = { showAddTask = true },
                    testTag = "add_task_empty_btn"
                )
            }
        } else if (viewMode == "KANBAN") {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LifeOsConstants.TASK_STATUSES.forEach { colStatus ->
                        val colItems = filtered.filter { it.status == colStatus }
                        TelemetryCard(modifier = Modifier.width(260.dp), contentPadding = 12.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(colStatus.replace("_", " "), style = MaterialTheme.typography.titleSmall)
                                StatusPill("${colItems.size}", MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(8.dp))
                            if (colItems.isEmpty()) {
                                Text("Empty column", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                colItems.forEach { task ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(task.title, style = MaterialTheme.typography.titleSmall)
                                            Text("${task.category} · ${task.priority}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.height(6.dp))
                                            val nextStatus = when (task.status) {
                                                "TODO" -> "IN_PROGRESS"
                                                "IN_PROGRESS" -> "DONE"
                                                else -> "TODO"
                                            }
                                            TextButton(
                                                onClick = { viewModel.updateTaskStatus(task.id, nextStatus) },
                                                contentPadding = PaddingValues(0.dp)
                                            ) {
                                                Text("Move -> ${nextStatus.replace("_", " ")}", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { task ->
                val isDone = task.status == "DONE"
                val prioColor = when (task.priority) {
                    "URGENT" -> StatusDanger
                    "HIGH" -> StatusWarning
                    else -> MaterialTheme.colorScheme.primary
                }
                TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isDone,
                            onCheckedChange = { checked ->
                                viewModel.updateTaskStatus(task.id, if (checked) "DONE" else "TODO")
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleMedium,
                                textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(task.priority, prioColor)
                                StatusPill(task.category, IndigoSecondaryDark)
                                if (task.recurrence != "NONE") StatusPill(task.recurrence, StatusInfo)
                            }
                        }
                        IconButton(onClick = {
                            launchGoogleCalendarEvent(context, task.title, task.description, task.dueDateMs)
                            viewModel.markTaskCalendarSynced(task.id)
                        }) {
                            Icon(
                                Icons.Default.Event,
                                contentDescription = "Sync task to Google Calendar",
                                tint = if (task.calendarSynced) StatusPositive else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.deleteItem("tasks", task.id, "Task") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete task")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddTask) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("CAREER") }
        var priority by remember { mutableStateOf("HIGH") }
        var recurrence by remember { mutableStateOf("NONE") }

        AlertDialog(
            onDismissRequest = { showAddTask = false },
            title = { Text("Create Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description (optional)") }, modifier = Modifier.fillMaxWidth())
                    ChoiceChipRow(LifeOsConstants.TASK_PRIORITIES, priority) { priority = it }
                    ChoiceChipRow(LifeOsConstants.TASK_RECURRENCES, recurrence) { recurrence = it }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LifeOsConstants.TASK_CATEGORIES.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        viewModel.addTask(
                            TaskItem(
                                title = title,
                                description = desc,
                                category = category,
                                priority = priority,
                                status = "TODO",
                                dueDateMs = System.currentTimeMillis() + 86_400_000L,
                                recurrence = recurrence
                            )
                        )
                        showAddTask = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddTask = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun WorkHoursScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val timer = state.workTimer
    var showManualDialog by remember { mutableStateOf(false) }

    val hrs = timer.elapsedSeconds / 3600
    val mins = (timer.elapsedSeconds % 3600) / 60
    val secs = timer.elapsedSeconds % 60
    val formattedClock = String.format(Locale.UK, "%02d:%02d:%02d", hrs, mins, secs)
    val totalLoggedMins = state.workSessions.sumOf { it.durationMinutes }
    val totalBreakMins = state.workSessions.sumOf { it.breakMinutes }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Work-Hour Tracker",
                subtitle = "Live focus timer, break tracking & session analytics",
                actionLabel = "Manual Log",
                onAction = { showManualDialog = true }
            )
        }

        // Live Timer Card
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    StatusPill(
                        text = when {
                            timer.onBreak -> "ON BREAK (${timer.breakSeconds / 60}m)"
                            timer.running && !timer.paused -> "RECORDING WORK"
                            timer.paused -> "PAUSED"
                            else -> "READY TO TRACK"
                        },
                        color = if (timer.running && !timer.paused) StatusPositive else StatusWarning
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = formattedClock,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 42.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = timer.sessionTitle,
                        onValueChange = { viewModel.updateTimerMeta(it, timer.sessionCategory) },
                        label = { Text("Current work activity") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!timer.running || timer.paused) {
                            Button(
                                onClick = { viewModel.startOrResumeTimer() },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("work_timer_start_btn")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(if (timer.paused) "Resume" else "Start")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.pauseTimer() },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Pause, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Pause")
                            }
                        }
                        if (timer.running) {
                            FilledTonalButton(
                                onClick = { viewModel.toggleBreakTimer() },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (timer.onBreak) "End Break" else "Break")
                            }
                            Button(
                                onClick = { viewModel.stopAndSaveTimer() },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                                modifier = Modifier.height(48.dp).testTag("work_timer_stop_btn")
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = null)
                                Text("Save")
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Total Logged", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LifeOsAnalyticsEngine.formatHoursMinutes(totalLoggedMins), style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFontFamily)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Total Breaks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${totalBreakMins}m", style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFontFamily)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Daily Target", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LifeOsAnalyticsEngine.formatHoursMinutes(state.profile.dailyWorkTargetMinutes), style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        }

        if (state.workSessions.isNotEmpty()) {
            item {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Recent Session Durations (Hours)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    BarSeriesChart(
                        values = state.workSessions.take(7).reversed().map { it.category to (it.durationMinutes / 60f) },
                        barColor = StatusWarning
                    )
                }
            }
            items(state.workSessions, key = { it.id }) { s ->
                TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.titleSmall)
                            Text("${s.category} · Break ${s.breakMinutes}m · ${LifeOsAnalyticsEngine.formatDate(s.startTimeMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(LifeOsAnalyticsEngine.formatHoursMinutes(s.durationMinutes), StatusPositive)
                            IconButton(onClick = { viewModel.deleteItem("workSessions", s.id, "Work session") }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete session", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showManualDialog) {
        var title by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Engineering") }
        var minsText by remember { mutableStateOf("120") }
        var breakText by remember { mutableStateOf("15") }

        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Manual Work Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Work description") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = minsText, onValueChange = { minsText = it }, label = { Text("Duration (minutes)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = breakText, onValueChange = { breakText = it }, label = { Text("Break (minutes)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val m = minsText.toIntOrNull()
                    if (title.isNotBlank() && m != null && m > 0) {
                        val now = System.currentTimeMillis()
                        viewModel.addWorkSession(
                            WorkSession(
                                title = title,
                                category = cat.ifBlank { "Work" },
                                startTimeMs = now - m * 60_000L,
                                endTimeMs = now,
                                durationMinutes = m,
                                breakMinutes = (breakText.toIntOrNull() ?: 0).coerceAtLeast(0)
                            )
                        )
                        showManualDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showManualDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun SleepTrackerScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    var showAddSleep by remember { mutableStateOf(false) }
    val avgMins = if (state.sleepRecords.isNotEmpty()) state.sleepRecords.map { it.durationMinutes }.average().roundToInt() else 0
    val avgQual = if (state.sleepRecords.isNotEmpty()) state.sleepRecords.map { it.qualityRating }.average() else 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Sleep Tracker",
                subtitle = "Target: ${LifeOsAnalyticsEngine.formatHoursMinutes(state.profile.dailySleepTargetMinutes)} per night",
                actionLabel = "Log Sleep",
                onAction = { showAddSleep = true }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                    Text("Average Duration", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (avgMins > 0) LifeOsAnalyticsEngine.formatHoursMinutes(avgMins) else "—", style = MaterialTheme.typography.headlineSmall, fontFamily = JetBrainsMonoFontFamily)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                    Text("Avg Quality", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (avgQual > 0) "${String.format(Locale.UK, "%.1f", avgQual)} / 5" else "—", style = MaterialTheme.typography.headlineSmall, fontFamily = JetBrainsMonoFontFamily, color = StatusPurple)
                }
            }
        }

        if (state.sleepRecords.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.Bedtime,
                    title = "Monitor Sleep Consistency",
                    description = "Log bedtime, wake duration, and quality rating (1–5) to track routine consistency against your sleep target.",
                    actionLabel = "Log First Night",
                    onAction = { showAddSleep = true },
                    testTag = "add_sleep_empty_btn"
                )
            }
        } else {
            item {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Recent Sleep Pattern (Hours)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    BarSeriesChart(
                        values = state.sleepRecords.take(7).reversed().map { it.dateLabel.takeLast(5) to (it.durationMinutes / 60f) },
                        barColor = StatusPurple
                    )
                }
            }
            items(state.sleepRecords, key = { it.id }) { rec ->
                TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.dateLabel, style = MaterialTheme.typography.titleMedium)
                            Text("Quality: ${rec.qualityRating}/5 · ${rec.notes.ifBlank { "No notes" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(LifeOsAnalyticsEngine.formatHoursMinutes(rec.durationMinutes), StatusPurple)
                            IconButton(onClick = { viewModel.deleteItem("sleepRecords", rec.id, "Sleep record") }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete sleep log", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddSleep) {
        val defaultDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.UK).format(Date()) }
        var dateLabel by remember { mutableStateOf(defaultDate) }
        var hoursText by remember { mutableStateOf("7.5") }
        var quality by remember { mutableStateOf(4) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddSleep = false },
            title = { Text("Log Sleep Record") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dateLabel, onValueChange = { dateLabel = it }, label = { Text("Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hoursText, onValueChange = { hoursText = it }, label = { Text("Sleep duration (hours)") }, modifier = Modifier.fillMaxWidth())
                    Text("Sleep Quality: $quality / 5", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { q ->
                            FilterChip(selected = quality == q, onClick = { quality = q }, label = { Text("$q★") })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val h = hoursText.toDoubleOrNull()
                    if (dateLabel.length >= 4 && h != null && h >= 0.5) {
                        val mins = (h * 60.0).roundToInt().coerceIn(30, 1440)
                        val now = System.currentTimeMillis()
                        viewModel.addSleepRecord(
                            SleepRecord(
                                dateLabel = dateLabel,
                                bedtimeMs = now - mins * 60_000L,
                                wakeTimeMs = now,
                                durationMinutes = mins,
                                qualityRating = quality,
                                notes = notes
                            )
                        )
                        showAddSleep = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddSleep = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ShoppingScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val base = state.profile.baseCurrency
    var showAdd by remember { mutableStateOf(false) }
    val estimatedTotal = state.shoppingItems.filter { !it.purchased }.sumOf {
        LifeOsAnalyticsEngine.convertCurrency(it.estimatedPrice * it.quantity, it.currency, base)
    }
    val actualSpent = state.shoppingItems.filter { it.purchased }.sumOf {
        val unit = if (it.actualPrice > 0) it.actualPrice else it.estimatedPrice
        LifeOsAnalyticsEngine.convertCurrency(unit * it.quantity, it.currency, base)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Shopping & Purchases", subtitle = "Estimated vs actual expenditure tracking", actionLabel = "Add Item", onAction = { showAdd = true })
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Pending Est.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LifeOsAnalyticsEngine.formatMoney(estimatedTotal, base), style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFontFamily)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Purchased Spend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(LifeOsAnalyticsEngine.formatMoney(actualSpent, base), style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFontFamily, color = StatusPositive)
                }
            }
        }

        if (state.shoppingItems.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.ShoppingBag,
                    title = "No Shopping Items",
                    description = "Track groceries, electronics, household items, estimated costs, and purchase history.",
                    actionLabel = "Add Shopping Item",
                    onAction = { showAdd = true }
                )
            }
        } else {
            items(state.shoppingItems, key = { it.id }) { item ->
                TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = item.purchased,
                            onCheckedChange = {
                                viewModel.toggleShoppingPurchased(item, if (item.actualPrice > 0) item.actualPrice else item.estimatedPrice)
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${item.name} (x${item.quantity})",
                                style = MaterialTheme.typography.titleSmall,
                                textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None
                            )
                            Text(
                                "${item.category} · Est: ${LifeOsAnalyticsEngine.formatMoney(item.estimatedPrice, item.currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.deleteItem("shoppingItems", item.id, "Shopping item") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete shopping item")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("1") }
        var price by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("GROCERIES") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Shopping Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Item name") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Est. price ($base)") }, modifier = Modifier.weight(2f))
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LifeOsConstants.SHOPPING_CATEGORIES.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.addShoppingItem(
                            ShoppingItem(
                                name = name,
                                category = category,
                                quantity = (qty.toIntOrNull() ?: 1).coerceAtLeast(1),
                                estimatedPrice = price.toDoubleOrNull() ?: 0.0,
                                currency = base
                            )
                        )
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun TravelScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val context = LocalContext.current
    val base = state.profile.baseCurrency
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Travel Planner", subtitle = "Itineraries, budgets, packing lists & Calendar sync", actionLabel = "Add Trip", onAction = { showAdd = true })
        }

        if (state.travelPlans.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.FlightTakeoff,
                    title = "Plan Upcoming Trips",
                    description = "Track departure countdowns, transport, accommodation, travel budgets, and packing checklists.",
                    actionLabel = "Add Travel Plan",
                    onAction = { showAdd = true }
                )
            }
        } else {
            items(state.travelPlans, key = { it.id }) { trip ->
                val daysUntil = max(0L, (trip.departureDateMs - System.currentTimeMillis()) / 86_400_000L)
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(trip.destination, style = MaterialTheme.typography.titleLarge)
                            Text("Departs ${LifeOsAnalyticsEngine.formatDate(trip.departureDateMs)} ($daysUntil days)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { viewModel.deleteItem("travelPlans", trip.id, "Travel plan") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete trip")
                        }
                    }
                    if (trip.transport.isNotBlank() || trip.accommodation.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Transport: ${trip.transport.ifBlank { "—" }} · Stay: ${trip.accommodation.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Budget: ${LifeOsAnalyticsEngine.formatMoney(trip.budget, trip.currency)} · Spent: ${LifeOsAnalyticsEngine.formatMoney(trip.actualSpent, trip.currency)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (trip.packingNotes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Packing: ${trip.packingNotes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        launchGoogleCalendarEvent(context, "Trip: ${trip.destination}", "Transport: ${trip.transport}\nStay: ${trip.accommodation}", trip.departureDateMs)
                    }) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add to Google Calendar")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAdd) {
        var dest by remember { mutableStateOf("") }
        var daysAhead by remember { mutableStateOf("30") }
        var transport by remember { mutableStateOf("") }
        var stay by remember { mutableStateOf("") }
        var budget by remember { mutableStateOf("") }
        var packing by remember { mutableStateOf("Passport, BRP/eVisa share code, charger") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Travel Plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dest, onValueChange = { dest = it }, label = { Text("Destination") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = daysAhead, onValueChange = { daysAhead = it }, label = { Text("Days from today") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = transport, onValueChange = { transport = it }, label = { Text("Flight / Train") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = stay, onValueChange = { stay = it }, label = { Text("Accommodation") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = budget, onValueChange = { budget = it }, label = { Text("Budget ($base)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = packing, onValueChange = { packing = it }, label = { Text("Packing checklist") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (dest.isNotBlank()) {
                        val dep = System.currentTimeMillis() + (daysAhead.toLongOrNull() ?: 14L).coerceAtLeast(1L) * 86_400_000L
                        viewModel.addTravelPlan(
                            TravelPlan(
                                destination = dest,
                                departureDateMs = dep,
                                returnDateMs = dep + 3L * 86_400_000L,
                                transport = transport,
                                accommodation = stay,
                                budget = budget.toDoubleOrNull() ?: 0.0,
                                currency = base,
                                packingNotes = packing
                            )
                        )
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
