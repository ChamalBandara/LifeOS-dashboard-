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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.LifeOsUiState
import com.example.viewmodel.LifeOsViewModel
import kotlin.math.roundToInt

@Composable
fun MyPerformanceScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val perf = state.performanceReport
    var showWeightDialog by remember { mutableStateOf(false) }

    // Build honest 28-day activity intensity from actual tasks, work sessions, and sleep logs
    val heatmapData = remember(state.tasks, state.workSessions, state.sleepRecords) {
        val now = System.currentTimeMillis()
        (27 downTo 0).map { daysAgo ->
            val start = now - (daysAgo + 1) * 86_400_000L
            val end = now - daysAgo * 86_400_000L
            val count = state.tasks.count { it.status == "DONE" && (it.updatedAt?.toDate()?.time ?: 0L) in start..end } +
                state.workSessions.count { it.startTimeMs in start..end } +
                state.sleepRecords.count { (it.createdAt?.toDate()?.time ?: 0L) in start..end }
            count.coerceIn(0, 3)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Personal Performance Engine",
                subtitle = "Transparent weighted scoring across 7 life pillars",
                actionLabel = "Weights",
                onAction = { showWeightDialog = true }
            )
        }

        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    PerformanceGauge(score = perf.overallScore, sizeDp = 116.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (perf.overallScore != null) "Overall Score: ${perf.overallScore}/100" else "Insufficient Data",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Active weight coverage: ${perf.activeWeightTotal}% (categories with no logs are excluded instead of penalized).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        perf.strongestCategory?.let {
                            StatusPill("Strongest: ${it.name} (${it.score?.roundToInt()}%)", StatusPositive)
                        }
                        perf.improvementCategory?.let {
                            StatusPill("Focus area: ${it.name} (${it.score?.roundToInt()}%)", StatusWarning)
                        }
                    }
                }
            }
        }

        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("28-Day Execution & Consistency Heatmap", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Derived strictly from completed tasks, logged work sessions, and sleep records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                ActivityHeatmapGrid(intensities = heatmapData)
            }
        }

        item {
            Text("Category Breakdown & Methodology", style = MaterialTheme.typography.titleMedium)
        }

        items(perf.categories) { cat ->
            TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${cat.name} (${cat.weight}%)", style = MaterialTheme.typography.titleSmall)
                        Text(cat.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (cat.insufficientData || cat.score == null) {
                        StatusPill("Insufficient Data", MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val sc = cat.score.roundToInt()
                        StatusPill("$sc / 100", if (sc >= 75) StatusPositive else if (sc >= 50) StatusWarning else StatusDanger)
                    }
                }
                if (!cat.insufficientData && cat.score != null) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (cat.score / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(7.dp)
                    )
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showWeightDialog) {
        val p = state.profile
        var wCareer by remember { mutableStateOf(p.careerWeight.toFloat()) }
        var wEdu by remember { mutableStateOf(p.educationWeight.toFloat()) }
        var wProd by remember { mutableStateOf(p.productivityWeight.toFloat()) }
        var wFin by remember { mutableStateOf(p.financeWeight.toFloat()) }
        var wWork by remember { mutableStateOf(p.workWeight.toFloat()) }
        var wSleep by remember { mutableStateOf(p.sleepWeight.toFloat()) }
        var wGoals by remember { mutableStateOf(p.goalsWeight.toFloat()) }
        val sum = (wCareer + wEdu + wProd + wFin + wWork + wSleep + wGoals).roundToInt()

        AlertDialog(
            onDismissRequest = { showWeightDialog = false },
            title = { Text("Customize Scoring Weights (Sum: $sum%)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    WeightSlider("Career", wCareer) { wCareer = it }
                    WeightSlider("Education", wEdu) { wEdu = it }
                    WeightSlider("Productivity", wProd) { wProd = it }
                    WeightSlider("Finance", wFin) { wFin = it }
                    WeightSlider("Work", wWork) { wWork = it }
                    WeightSlider("Sleep", wSleep) { wSleep = it }
                    WeightSlider("Life Goals", wGoals) { wGoals = it }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateProfileSettings(
                        mapOf(
                            "careerWeight" to wCareer.roundToInt(),
                            "educationWeight" to wEdu.roundToInt(),
                            "productivityWeight" to wProd.roundToInt(),
                            "financeWeight" to wFin.roundToInt(),
                            "workWeight" to wWork.roundToInt(),
                            "sleepWeight" to wSleep.roundToInt(),
                            "goalsWeight" to wGoals.roundToInt()
                        ),
                        "Scoring weights updated"
                    )
                    showWeightDialog = false
                }) { Text("Save Weights") }
            },
            dismissButton = { TextButton(onClick = { showWeightDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun WeightSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label (${value.roundToInt()}%)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(105.dp))
        Slider(value = value, onValueChange = onChange, valueRange = 0f..50f, modifier = Modifier.weight(1f))
    }
}

@Composable
fun LifeGoalsScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    var selectedLevel by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(state.lifeGoals, selectedLevel) {
        if (selectedLevel == "ALL") state.lifeGoals else state.lifeGoals.filter { it.level == selectedLevel }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "My Life Roadmap",
                subtitle = "Long-term -> Annual -> Quarterly -> Monthly -> Weekly goals",
                actionLabel = "Add Goal",
                onAction = { showAddDialog = true }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("ALL") + LifeOsConstants.LIFE_GOAL_LEVELS).forEach { lvl ->
                    FilterChip(
                        selected = selectedLevel == lvl,
                        onClick = { selectedLevel = lvl },
                        label = { Text(lvl.replace("_", " "), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.Flag,
                    title = "Build Your Life Roadmap",
                    description = "Connect long-term ambitions to annual goals, quarterly milestones, and weekly objectives.",
                    actionLabel = "Create First Life Goal",
                    onAction = { showAddDialog = true },
                    testTag = "add_life_goal_empty_btn"
                )
            }
        } else {
            items(filtered, key = { it.id }) { goal ->
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(goal.level.replace("_", " "), IndigoSecondaryDark)
                            StatusPill(goal.category, MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { viewModel.deleteItem("lifeGoals", goal.id, "Life goal") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete goal", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(goal.title, style = MaterialTheme.typography.titleMedium)
                    if (goal.targetOutcome.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Outcome: ${goal.targetOutcome}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${goal.progressPercent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(42.dp))
                        Slider(
                            value = goal.progressPercent.toFloat(),
                            onValueChange = { viewModel.updateLifeGoalProgress(goal.id, it.roundToInt()) },
                            valueRange = 0f..100f,
                            steps = 19,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var outcome by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("CAREER") }
        var level by remember { mutableStateOf("ANNUAL") }
        var priority by remember { mutableStateOf("HIGH") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Life Goal / Milestone") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal title") }, modifier = Modifier.fillMaxWidth().testTag("life_goal_title_input"))
                    OutlinedTextField(value = outcome, onValueChange = { outcome = it }, label = { Text("Target outcome / criteria") }, modifier = Modifier.fillMaxWidth())
                    Text("Hierarchy Level", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LifeOsConstants.LIFE_GOAL_LEVELS.forEach { l ->
                            FilterChip(selected = level == l, onClick = { level = l }, label = { Text(l.replace("_", " "), style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LifeOsConstants.LIFE_GOAL_CATEGORIES.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    ChoiceChipRow(listOf("LOW", "MEDIUM", "HIGH"), priority) { priority = it }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        viewModel.addLifeGoal(
                            LifeGoal(
                                title = title,
                                category = category,
                                level = level,
                                priority = priority,
                                startDateMs = System.currentTimeMillis(),
                                targetDateMs = System.currentTimeMillis() + 90L * 86_400_000L,
                                targetOutcome = outcome,
                                status = "ACTIVE"
                            )
                        )
                        showAddDialog = false
                    }
                }, modifier = Modifier.testTag("life_goal_save_btn")) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}
