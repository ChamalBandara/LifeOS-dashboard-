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
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.domain.LifeOsAnalyticsEngine
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.LifeOsUiState
import com.example.viewmodel.LifeOsViewModel
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CareerDevelopmentScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel,
    onOpenReadiness: () -> Unit,
    onAskAiRoadmap: () -> Unit
) {
    var selectedDomain by remember { mutableStateOf("ALL") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(state.careerGoals, selectedDomain) {
        if (selectedDomain == "ALL") state.careerGoals else state.careerGoals.filter { it.domain == selectedDomain }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Career Development",
                subtitle = "AI, DevOps, DevSecOps, Cloud, Cybersecurity & ML pathways",
                actionLabel = "Add Goal",
                onAction = { showAddDialog = true }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onOpenReadiness, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                    Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Readiness (${state.careerReadinessPercent?.let { "$it%" } ?: "—"})")
                }
                Button(onClick = onAskAiRoadmap, modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Roadmap")
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("ALL") + LifeOsConstants.CAREER_DOMAINS).forEach { dom ->
                    FilterChip(selected = selectedDomain == dom, onClick = { selectedDomain = dom }, label = { Text(dom, style = MaterialTheme.typography.labelSmall) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.WorkspacePremium,
                    title = "Define Your Career Pathways",
                    description = "Track target roles in AI, DevSecOps, Cloud & Cybersecurity with certifications and portfolio projects.",
                    actionLabel = "Add Career Goal",
                    onAction = { showAddDialog = true },
                    testTag = "add_career_goal_btn"
                )
            }
        } else {
            items(filtered, key = { it.id }) { goal ->
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(goal.horizon, IndigoSecondaryDark)
                            StatusPill(goal.domain.ifBlank { "Tech" }, MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { viewModel.deleteItem("careerGoals", goal.id, "Career goal") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete career goal")
                        }
                    }
                    Text(goal.title, style = MaterialTheme.typography.titleMedium)
                    Text("Target role: ${goal.targetRole}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    if (goal.certificationTarget.isNotBlank()) {
                        Text("Certification: ${goal.certificationTarget}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (goal.projectTarget.isNotBlank()) {
                        Text("Portfolio Project: ${goal.projectTarget}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${goal.progressPercent}%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(42.dp))
                        Slider(
                            value = goal.progressPercent.toFloat(),
                            onValueChange = { viewModel.updateCareerGoalProgress(goal.id, it.roundToInt()) },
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
        var targetRole by remember { mutableStateOf("DevSecOps Engineer") }
        var domain by remember { mutableStateOf("DevSecOps") }
        var horizon by remember { mutableStateOf("SHORT") }
        var cert by remember { mutableStateOf("") }
        var project by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Career Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Goal title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = targetRole, onValueChange = { targetRole = it }, label = { Text("Target job role") }, modifier = Modifier.fillMaxWidth())
                    ChoiceChipRow(listOf("SHORT", "MEDIUM", "LONG"), horizon) { horizon = it }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LifeOsConstants.CAREER_DOMAINS.forEach { d ->
                            FilterChip(selected = domain == d, onClick = { domain = d }, label = { Text(d, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(value = cert, onValueChange = { cert = it }, label = { Text("Target certification (optional)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = project, onValueChange = { project = it }, label = { Text("Portfolio project (optional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && targetRole.isNotBlank()) {
                        viewModel.addCareerGoal(
                            CareerGoal(
                                title = title,
                                targetRole = targetRole,
                                horizon = horizon,
                                domain = domain,
                                certificationTarget = cert,
                                projectTarget = project,
                                status = "ACTIVE"
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CareerReadinessScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    var showAddSkill by remember { mutableStateOf(false) }
    val readiness = state.careerReadinessPercent
    val achieved = state.careerSkills.count { it.status == "ACHIEVED" }
    val learning = state.careerSkills.count { it.status == "LEARNING" }
    val needsWork = state.careerSkills.count { it.status == "NEEDS_IMPROVEMENT" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Career Readiness Tracker",
                subtitle = "8-dimension competency audit across target roles",
                actionLabel = "Add Skill",
                onAction = { showAddSkill = true }
            )
        }

        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    PerformanceGauge(score = readiness, sizeDp = 96.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Overall Readiness", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("$achieved Achieved", StatusPositive)
                            StatusPill("$learning Learning", StatusInfo)
                        }
                        StatusPill("$needsWork Needs Improvement", StatusWarning)
                    }
                }
            }
        }

        if (state.careerSkills.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.Psychology,
                    title = "Assess Your Skill Readiness",
                    description = "Add technical skills, languages, cloud platforms, certifications, and projects to measure role readiness.",
                    actionLabel = "Add First Skill",
                    onAction = { showAddSkill = true },
                    testTag = "add_career_skill_btn"
                )
            }
        } else {
            items(state.careerSkills, key = { it.id }) { skill ->
                val pillColor = when (skill.status) {
                    "ACHIEVED" -> StatusPositive
                    "LEARNING" -> StatusInfo
                    else -> StatusWarning
                }
                TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(skill.name, style = MaterialTheme.typography.titleMedium)
                            Text("${skill.targetRole} · ${skill.dimension}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(skill.status.replace("_", " "), pillColor)
                            IconButton(onClick = { viewModel.deleteItem("careerSkills", skill.id, "Skill") }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete skill", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${skill.currentProficiency}%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(42.dp))
                        Slider(
                            value = skill.currentProficiency.toFloat(),
                            onValueChange = { viewModel.updateCareerSkill(skill.id, it.roundToInt()) },
                            valueRange = 0f..100f,
                            steps = 19,
                            modifier = Modifier.weight(1f)
                        )
                        Text("/ ${skill.targetProficiency}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddSkill) {
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("DevSecOps Engineer") }
        var dimension by remember { mutableStateOf("CLOUD") }
        var current by remember { mutableStateOf(40f) }

        AlertDialog(
            onDismissRequest = { showAddSkill = false },
            title = { Text("Add Career Skill") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Skill / Certification / Tool") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Target role") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LifeOsConstants.SKILL_DIMENSIONS.forEach { d ->
                            FilterChip(selected = dimension == d, onClick = { dimension = d }, label = { Text(d, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Text("Current Proficiency: ${current.roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = current, onValueChange = { current = it }, valueRange = 0f..100f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && role.isNotBlank()) {
                        val prof = current.roundToInt()
                        val st = when {
                            prof >= 80 -> "ACHIEVED"
                            prof >= 40 -> "LEARNING"
                            else -> "NEEDS_IMPROVEMENT"
                        }
                        viewModel.addCareerSkill(CareerSkill(name = name, targetRole = role, dimension = dimension, currentProficiency = prof, targetProficiency = 85, status = st))
                        showAddSkill = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddSkill = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun EducationScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val context = LocalContext.current
    var showAddCourse by remember { mutableStateOf(false) }

    val totalHours = state.courses.sumOf { it.studyHoursLogged }
    val completed = state.courses.count { it.status == "COMPLETED" }
    val certs = state.courses.count { it.certified }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Education & Learning",
                subtitle = "Courses, study hours, lessons & professional certifications",
                actionLabel = "Add Course",
                onAction = { showAddCourse = true }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Study Hours", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${String.format(Locale.UK, "%.1f", totalHours)}h", style = MaterialTheme.typography.headlineSmall, fontFamily = JetBrainsMonoFontFamily)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Completed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$completed / ${state.courses.size}", style = MaterialTheme.typography.headlineSmall, fontFamily = JetBrainsMonoFontFamily)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                    Text("Certs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$certs", style = MaterialTheme.typography.headlineSmall, fontFamily = JetBrainsMonoFontFamily, color = StatusPositive)
                }
            }
        }

        if (state.courses.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.School,
                    title = "Track Courses & Certifications",
                    description = "Record course URLs, study hours, lesson completion, and sync study blocks to Google Calendar.",
                    actionLabel = "Add Course",
                    onAction = { showAddCourse = true },
                    testTag = "add_course_empty_btn"
                )
            }
        } else {
            items(state.courses, key = { it.id }) { course ->
                val pct = (course.completedLessons.toFloat() / course.totalLessons.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(course.title, style = MaterialTheme.typography.titleMedium)
                            Text("${course.provider.ifBlank { "Self-study" }} · ${String.format(Locale.UK, "%.1f", course.studyHoursLogged)}h logged", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteItem("courses", course.id, "Course") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete course")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(7.dp))
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${course.completedLessons}/${course.totalLessons} lessons", style = MaterialTheme.typography.labelMedium)
                        StatusPill(if (course.certified) "CERTIFIED" else course.status.replace("_", " "), if (course.certified) StatusPositive else StatusInfo)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            val nextLessons = (course.completedLessons + 1).coerceAtMost(course.totalLessons)
                            viewModel.updateCourseProgress(course, nextLessons, course.studyHoursLogged + 1.0, course.certified)
                        }) { Text("+1 Lesson & +1h") }
                        OutlinedButton(onClick = {
                            launchGoogleCalendarEvent(context, "Study: ${course.title}", "LifeOS scheduled study session", System.currentTimeMillis() + 3_600_000L)
                        }) {
                            Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Calendar")
                        }
                        if (course.url.isNotBlank()) {
                            IconButton(onClick = { openExternalUrl(context, course.url) }) {
                                Icon(Icons.Default.OpenInNew, contentDescription = "Open course link")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddCourse) {
        var title by remember { mutableStateOf("") }
        var provider by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var lessonsText by remember { mutableStateOf("20") }
        var certName by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddCourse = false },
            title = { Text("Add Course / Certification") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Course title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text("Platform / Provider") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Course URL (optional)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = lessonsText, onValueChange = { lessonsText = it }, label = { Text("Total lessons") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = certName, onValueChange = { certName = it }, label = { Text("Certification name (optional)") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        viewModel.addCourse(
                            CourseItem(
                                title = title,
                                provider = provider,
                                url = url,
                                totalLessons = (lessonsText.toIntOrNull() ?: 10).coerceAtLeast(1),
                                certificationName = certName,
                                status = "IN_PROGRESS"
                            )
                        )
                        showAddCourse = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddCourse = false }) { Text("Cancel") } }
        )
    }
}
