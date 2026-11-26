package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.domain.LifeOsAnalyticsEngine
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.LifeOsUiState
import com.example.viewmodel.LifeOsViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun UkVisaTrackerScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val context = LocalContext.current
    val visa = state.primaryVisa
    val countdown = state.visaCountdown
    var showEditDialog by remember { mutableStateOf(false) }

    val urgencyColor = when (countdown?.urgencyLevel) {
        "CRITICAL" -> StatusDanger
        "WARNING" -> StatusWarning
        "PLANNING" -> AmberTertiaryDark
        else -> StatusPositive
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "UK Graduate Route (PSW) Visa",
                subtitle = "Expiry countdown, passport dates & milestone alerts",
                actionLabel = if (visa == null) "Setup Visa" else "Edit Dates",
                onAction = { showEditDialog = true }
            )
        }

        if (visa == null || countdown == null) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.Public,
                    title = "Configure Your UK Visa Countdown",
                    description = "Enter your UK Graduate Route issue date, expiry date, and passport expiration to activate 180/120/90/60/30/14/7-day alerts.",
                    actionLabel = "Enter Visa Details",
                    onAction = { showEditDialog = true },
                    testTag = "setup_visa_btn"
                )
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = urgencyColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.5.dp, urgencyColor.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        StatusPill(countdown.visaType.uppercase(), urgencyColor)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "${countdown.daysRemaining}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 52.sp,
                            color = urgencyColor
                        )
                        Text("DAYS REMAINING", style = MaterialTheme.typography.labelLarge, color = urgencyColor)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${countdown.monthsRemaining} months, ${countdown.extraDays} days · Expires ${LifeOsAnalyticsEngine.formatDate(visa.expiryDateMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (countdown.passportDaysRemaining != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Passport expires ${LifeOsAnalyticsEngine.formatDate(visa.passportExpiryMs)} (${countdown.passportDaysRemaining} days)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(onClick = {
                            launchGoogleCalendarEvent(
                                context,
                                "UK Visa Expiry: ${visa.visaType}",
                                "Important immigration deadline monitored by LifeOS.",
                                visa.expiryDateMs
                            )
                        }) {
                            Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Expiry Reminder to Calendar")
                        }
                    }
                }
            }

            item {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Configured Alert Milestones", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val alerts = visa.alertDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        alerts.forEach { d ->
                            val reached = countdown.daysRemaining <= d
                            StatusPill("${d}d", if (reached) StatusDanger else MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (visa.customDeadlineTitle.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Custom Deadline: ${visa.customDeadlineTitle} (${LifeOsAnalyticsEngine.formatDate(visa.customDeadlineDateMs)})", style = MaterialTheme.typography.bodySmall)
                    }
                    if (visa.notes.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Notes: ${visa.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Official UK Government Resources
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Official UK Government Immigration Resources", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                GovResourceRow("GOV.UK — Graduate Visa Overview") {
                    openExternalUrl(context, "https://www.gov.uk/graduate-visa")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GovResourceRow("GOV.UK — Skilled Worker Visa") {
                    openExternalUrl(context, "https://www.gov.uk/skilled-worker-visa")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GovResourceRow("GOV.UK — Register of Licensed Sponsors") {
                    openExternalUrl(context, "https://www.gov.uk/government/publications/register-of-licensed-sponsors-workers")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GovResourceRow("GOV.UK — View & Prove Immigration Status (eVisa)") {
                    openExternalUrl(context, "https://www.gov.uk/view-prove-immigration-status")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Notice: This module monitors dates and reminders only and does not provide legal immigration advice or eligibility decisions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusWarning
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEditDialog) {
        val sdf = remember { SimpleDateFormat("yyyy-MM-dd", Locale.UK) }
        var visaType by remember { mutableStateOf(visa?.visaType ?: "UK Graduate Route (PSW)") }
        var issueDateStr by remember { mutableStateOf(if ((visa?.issueDateMs ?: 0L) > 0L) sdf.format(visa!!.issueDateMs) else "2025-11-01") }
        var expiryDateStr by remember { mutableStateOf(if ((visa?.expiryDateMs ?: 0L) > 0L) sdf.format(visa!!.expiryDateMs) else "2027-11-01") }
        var passportDateStr by remember { mutableStateOf(if ((visa?.passportExpiryMs ?: 0L) > 0L) sdf.format(visa!!.passportExpiryMs) else "2031-06-01") }
        var alertsCsv by remember { mutableStateOf(visa?.alertDaysCsv ?: "180,120,90,60,30,14,7") }
        var customTitle by remember { mutableStateOf(visa?.customDeadlineTitle ?: "") }
        var notes by remember { mutableStateOf(visa?.notes ?: "") }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("UK Visa Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = visaType, onValueChange = { visaType = it }, label = { Text("Visa type") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = issueDateStr, onValueChange = { issueDateStr = it }, label = { Text("Issue Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = expiryDateStr, onValueChange = { expiryDateStr = it }, label = { Text("Expiry Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = passportDateStr, onValueChange = { passportDateStr = it }, label = { Text("Passport Expiry (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = alertsCsv, onValueChange = { alertsCsv = it }, label = { Text("Alert days CSV") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = customTitle, onValueChange = { customTitle = it }, label = { Text("Custom deadline label (optional)") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val expMs = runCatching { sdf.parse(expiryDateStr)?.time }.getOrNull()
                    if (visaType.isNotBlank() && expMs != null) {
                        val issueMs = runCatching { sdf.parse(issueDateStr)?.time }.getOrNull() ?: 0L
                        val passMs = runCatching { sdf.parse(passportDateStr)?.time }.getOrNull() ?: 0L
                        viewModel.saveVisaRecord(
                            VisaRecord(
                                id = visa?.id ?: "uk_psw_primary",
                                visaType = visaType,
                                issueDateMs = issueMs,
                                expiryDateMs = expMs,
                                passportExpiryMs = passMs,
                                alertDaysCsv = alertsCsv.ifBlank { "180,120,90,60,30,14,7" },
                                customDeadlineTitle = customTitle,
                                notes = notes
                            )
                        )
                        showEditDialog = false
                    }
                }) { Text("Save Visa") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GovResourceRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onClick) {
            Text("Open")
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun JobDiscoveryScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel,
    onOpenApplications: () -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedMode by remember { mutableStateOf("ALL") }
    var showAddOpportunity by remember { mutableStateOf(false) }

    val discovered = remember(state.jobApplications, selectedCategory, selectedMode) {
        state.jobApplications
            .filter { it.stage in listOf("DISCOVERED", "SHORTLISTED") }
            .filter { selectedCategory == "ALL" || it.category == selectedCategory }
            .filter { selectedMode == "ALL" || it.workMode == selectedMode }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Job Discovery Hub",
                subtitle = "UK-first AI, ML, DevOps, DevSecOps, Cloud & Cybersecurity roles",
                actionLabel = "Log Vacancy",
                onAction = { showAddOpportunity = true }
            )
        }

        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Text("Permitted Job Boards & API Transparency", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "LifeOS never fabricates vacancies or scrapes sites against terms. Search official UK job portals below or configure Adzuna/Reed UK API keys in AI Studio Secrets, then save verified roles directly into your pipeline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openExternalUrl(context, "https://www.reed.co.uk/jobs/devsecops-jobs") }) { Text("Reed UK") }
                    OutlinedButton(onClick = { openExternalUrl(context, "https://www.adzuna.co.uk/jobs/search?q=ai+devops+engineer") }) { Text("Adzuna UK") }
                    OutlinedButton(onClick = { openExternalUrl(context, "https://www.gov.uk/find-a-job") }) { Text("GOV.UK Jobs") }
                    FilledTonalButton(onClick = onOpenApplications) { Text("Open Kanban (${state.jobApplications.size})") }
                }
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf("ALL") + LifeOsConstants.JOB_CATEGORIES).forEach { cat ->
                    FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat, style = MaterialTheme.typography.labelSmall) })
                }
            }
        }

        item {
            ChoiceChipRow(listOf("ALL", "REMOTE", "HYBRID", "ONSITE"), selectedMode) { selectedMode = it }
        }

        if (discovered.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.TravelExplore,
                    title = "No Saved Opportunities Yet",
                    description = "Save real job listings you discover across AI, DevSecOps, Cloud & Cybersecurity with salary, location, and URL.",
                    actionLabel = "Save Job Opportunity",
                    onAction = { showAddOpportunity = true },
                    testTag = "add_job_opportunity_btn"
                )
            }
        } else {
            items(discovered, key = { it.id }) { job ->
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(job.jobTitle, style = MaterialTheme.typography.titleMedium)
                            Text("${job.company} · ${job.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        StatusPill(if (job.verified) "VERIFIED" else "UNVERIFIED", if (job.verified) StatusPositive else StatusWarning)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(job.workMode, StatusInfo)
                        if (job.salaryText.isNotBlank()) StatusPill(job.salaryText, StatusPositive)
                        StatusPill(job.stage, IndigoSecondaryDark)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.moveJobStage(job, "CV_PREPARED") }) {
                            Text("Start Application")
                        }
                        if (job.jobUrl.isNotBlank()) {
                            OutlinedButton(onClick = { openExternalUrl(context, job.jobUrl) }) {
                                Text("Open URL")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddOpportunity) {
        AddJobDialog(
            initialStage = "DISCOVERED",
            onDismiss = { showAddOpportunity = false },
            onSave = {
                viewModel.addJobApplication(it)
                showAddOpportunity = false
            }
        )
    }
}

@Composable
fun JobApplicationsScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val context = LocalContext.current
    var viewMode by remember { mutableStateOf("KANBAN") }
    var search by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }

    val apps = remember(state.jobApplications, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) state.jobApplications
        else state.jobApplications.filter {
            it.jobTitle.lowercase().contains(q) || it.company.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }

    val submitted = state.jobApplications.count { it.stage !in listOf("DISCOVERED", "SHORTLISTED", "UNDER_REVIEW", "CV_PREPARED") }
    val interviews = state.jobApplications.count { it.stage.contains("INTERVIEW") }
    val offers = state.jobApplications.count { it.stage == "OFFER" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Job Application Command Centre",
                subtitle = "12-stage Kanban pipeline, status history & analytics",
                actionLabel = "Add App",
                onAction = { showAdd = true }
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 10.dp) {
                    Text("Submitted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$submitted", style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFontFamily)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 10.dp) {
                    Text("Interviews", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$interviews", style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFontFamily, color = StatusInfo)
                }
                TelemetryCard(modifier = Modifier.weight(1f), contentPadding = 10.dp) {
                    Text("Offers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$offers", style = MaterialTheme.typography.titleLarge, fontFamily = JetBrainsMonoFontFamily, color = StatusPositive)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search role or company...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(selected = viewMode == "KANBAN", onClick = { viewMode = "KANBAN" }, label = { Text("Kanban") })
                FilterChip(selected = viewMode == "LIST", onClick = { viewMode = "LIST" }, label = { Text("List") })
            }
        }

        if (apps.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.Work,
                    title = "Track Every Job Application Stage",
                    description = "Move applications across all 12 stages from Discovered to Offer Received with automatic history logs.",
                    actionLabel = "Add Application",
                    onAction = { showAdd = true },
                    testTag = "add_job_app_empty_btn"
                )
            }
        } else if (viewMode == "KANBAN") {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LifeOsConstants.JOB_STAGES.forEachIndexed { stageIndex, stage ->
                        val col = apps.filter { it.stage == stage }
                        TelemetryCard(modifier = Modifier.width(270.dp), contentPadding = 12.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stage.replace("_", " "), style = MaterialTheme.typography.labelLarge)
                                StatusPill("${col.size}", MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(8.dp))
                            if (col.isEmpty()) {
                                Text("No roles in stage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                col.forEach { app ->
                                    Surface(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(app.jobTitle, style = MaterialTheme.typography.titleSmall)
                                            Text("${app.company} · ${app.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (app.cvVersion.isNotBlank()) {
                                                Text("CV: ${app.cvVersion}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (stageIndex < LifeOsConstants.JOB_STAGES.lastIndex) {
                                                    val next = LifeOsConstants.JOB_STAGES[stageIndex + 1]
                                                    FilledTonalButton(
                                                        onClick = { viewModel.moveJobStage(app, next) },
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                                    ) {
                                                        Text("-> ${next.replace("_", " ").take(12)}", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                                IconButton(onClick = { viewModel.deleteItem("jobApplications", app.id, "Application") }) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete application", modifier = Modifier.size(16.dp))
                                                }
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
            items(apps, key = { it.id }) { app ->
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.jobTitle, style = MaterialTheme.typography.titleMedium)
                            Text("${app.company} · ${app.location} · ${app.workMode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteItem("jobApplications", app.id, "Application") }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete application")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(app.stage.replace("_", " "), IndigoSecondaryDark)
                        if (app.salaryText.isNotBlank()) StatusPill(app.salaryText, StatusPositive)
                    }
                    if (app.stageHistory.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("History:\n${app.stageHistory}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val idx = LifeOsConstants.JOB_STAGES.indexOf(app.stage)
                        if (idx in 0 until LifeOsConstants.JOB_STAGES.lastIndex) {
                            Button(onClick = { viewModel.moveJobStage(app, LifeOsConstants.JOB_STAGES[idx + 1]) }) {
                                Text("Advance Stage")
                            }
                        }
                        OutlinedButton(onClick = {
                            launchGoogleCalendarEvent(context, "Interview/Follow-up: ${app.jobTitle} @ ${app.company}", app.notes, System.currentTimeMillis() + 86_400_000L)
                        }) { Text("Calendar") }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAdd) {
        AddJobDialog(
            initialStage = "SUBMITTED",
            onDismiss = { showAdd = false },
            onSave = {
                viewModel.addJobApplication(it)
                showAdd = false
            }
        )
    }
}

@Composable
private fun AddJobDialog(
    initialStage: String,
    onDismiss: () -> Unit,
    onSave: (JobApplication) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var company by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("London, UK") }
    var category by remember { mutableStateOf("DevSecOps Engineer") }
    var workMode by remember { mutableStateOf("HYBRID") }
    var salary by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var cvVersion by remember { mutableStateOf("CV_DevSecOps_v1") }
    var stage by remember { mutableStateOf(initialStage) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Job Role / Application") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Job title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = salary, onValueChange = { salary = it }, label = { Text("Salary range (optional)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Original application URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cvVersion, onValueChange = { cvVersion = it }, label = { Text("CV version") }, modifier = Modifier.fillMaxWidth())
                ChoiceChipRow(LifeOsConstants.WORK_MODES, workMode) { workMode = it }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LifeOsConstants.JOB_STAGES.take(7).forEach { st ->
                        FilterChip(selected = stage == st, onClick = { stage = st }, label = { Text(st.replace("_", " "), style = MaterialTheme.typography.labelSmall) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank() && company.isNotBlank()) {
                    onSave(
                        JobApplication(
                            jobTitle = title,
                            company = company,
                            category = category,
                            location = location,
                            workMode = workMode,
                            salaryText = salary,
                            jobUrl = url,
                            stage = stage,
                            applicationDateMs = System.currentTimeMillis(),
                            cvVersion = cvVersion,
                            verified = true,
                            stageHistory = "${LifeOsAnalyticsEngine.formatDate(System.currentTimeMillis())}: Created in $stage"
                        )
                    )
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
