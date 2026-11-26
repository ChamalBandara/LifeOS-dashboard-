package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.*
import com.example.domain.LifeOsAnalyticsEngine
import com.example.firebase.signOutUser
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.LifeOsUiState
import com.example.viewmodel.LifeOsViewModel

@Composable
fun AiAssistantScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    var promptText by remember { mutableStateOf("") }
    val quickQuestions = remember {
        listOf(
            "What should I focus on today?",
            "What is my career readiness score and what skills should I learn next?",
            "How much did I spend this month and what is my current net worth?",
            "How much have I invested in the Colombo Stock Exchange?",
            "How many days remain before my UK visa expires?",
            "Which job applications need follow-up?",
            "How many hours did I work and how consistent was my sleep?",
            "Am I on track to achieve my annual goals?"
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        SectionHeader(
            title = "AI Personal Assistant",
            subtitle = "Powered by Gemini · Grounded strictly in your live LifeOS data"
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickQuestions.forEach { q ->
                SuggestionChip(
                    onClick = { viewModel.askAiAssistant(q) },
                    label = { Text(q, maxLines = 1) }
                )
            }
        }

        if (!state.aiError.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = StatusDanger.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.4f))
            ) {
                Text(
                    text = state.aiError,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusDanger,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.chatMessages.isEmpty()) {
                item {
                    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text("Ask anything about your LifeOS records", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Gemini reads your real Firestore snapshot (tasks, work hours, sleep, finances, CSE/US/UK portfolio, job applications, and UK visa countdown). It never invents statistics and asks for confirmation before saving actions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(state.chatMessages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (isUser) "You" else "LifeOS Gemini Assistant",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isUser) MaterialTheme.colorScheme.primary else IndigoSecondaryDark
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = msg.text.ifBlank { "Analyzing your live records..." },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (!msg.suggestedTaskTitle.isNullOrBlank()) {
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(onClick = {
                                    viewModel.addTask(
                                        TaskItem(
                                            title = msg.suggestedTaskTitle,
                                            category = "CAREER",
                                            priority = "HIGH",
                                            status = "TODO",
                                            dueDateMs = System.currentTimeMillis() + 86_400_000L
                                        )
                                    )
                                }) {
                                    Icon(Icons.Default.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Confirm: Save as Daily Task")
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                placeholder = { Text("Ask LifeOS Assistant...") },
                modifier = Modifier.weight(1f).testTag("ai_chat_input"),
                maxLines = 3
            )
            FilledIconButton(
                onClick = {
                    val q = promptText.trim()
                    if (q.isNotEmpty()) {
                        promptText = ""
                        viewModel.askAiAssistant(q)
                    }
                },
                enabled = !state.aiStreaming && promptText.isNotBlank(),
                modifier = Modifier.size(52.dp).testTag("ai_chat_send_btn")
            ) {
                if (state.aiStreaming) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt")
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val context = LocalContext.current
    var selectedPeriod by remember { mutableStateOf("Weekly") }
    var pdfStatus by remember { mutableStateOf<String?>(null) }

    val fin = state.financialSummary
    val perf = state.performanceReport

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Reports & Analytics", subtitle = "Daily, Weekly, Monthly & Annual exports (CSV / PDF + AI)")
        }

        item {
            ChoiceChipRow(listOf("Daily", "Weekly", "Monthly", "Annual"), selectedPeriod) { selectedPeriod = it }
        }

        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("$selectedPeriod LifeOS Summary", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Performance Score: ${perf.overallScore?.let { "$it / 100" } ?: "Insufficient Data"}", style = MaterialTheme.typography.bodyMedium)
                Text("Tasks Completed: ${state.tasks.count { it.status == "DONE" }} / ${state.tasks.size}", style = MaterialTheme.typography.bodyMedium)
                Text("Work Logged: ${LifeOsAnalyticsEngine.formatHoursMinutes(state.workSessions.sumOf { it.durationMinutes })}", style = MaterialTheme.typography.bodyMedium)
                Text("Study Hours: ${String.format("%.1f", state.courses.sumOf { it.studyHoursLogged })}h across ${state.courses.size} courses", style = MaterialTheme.typography.bodyMedium)
                Text("Net Worth (${fin.baseCurrency}): ${LifeOsAnalyticsEngine.formatMoney(fin.estimatedNetWorth, fin.baseCurrency)}", style = MaterialTheme.typography.bodyMedium)
                Text("Investments (${fin.baseCurrency}): ${LifeOsAnalyticsEngine.formatMoney(fin.investmentPortfolioValue, fin.baseCurrency)}", style = MaterialTheme.typography.bodyMedium)
                Text("Job Applications: ${state.jobApplications.size} total · ${state.jobApplications.count { it.stage == "OFFER" }} offers", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.generateAiExecutiveReport(selectedPeriod) },
                        enabled = !state.generatingReport,
                        modifier = Modifier.weight(1f).testTag("generate_ai_report_btn")
                    ) {
                        if (state.generatingReport) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI Narrative")
                        }
                    }
                    OutlinedButton(onClick = {
                        val csv = LifeOsAnalyticsEngine.buildCsvExport(state.profile, state.tasks, state.transactions, state.investments, state.jobApplications)
                        shareTextReport(context, "LifeOS $selectedPeriod Export (CSV)", csv)
                    }) { Text("Export CSV") }
                    OutlinedButton(onClick = {
                        val lines = listOf(
                            "LifeOS $selectedPeriod Executive Report",
                            "User: ${state.profile.displayName}",
                            "Performance Score: ${perf.overallScore ?: "N/A"}/100",
                            "Tasks Done: ${state.tasks.count { it.status == "DONE" }}/${state.tasks.size}",
                            "Net Worth: ${LifeOsAnalyticsEngine.formatMoney(fin.estimatedNetWorth, fin.baseCurrency)}",
                            "Portfolio: ${LifeOsAnalyticsEngine.formatMoney(fin.investmentPortfolioValue, fin.baseCurrency)}",
                            "Jobs Tracked: ${state.jobApplications.size}"
                        ) + (state.generatedReportText?.lines() ?: emptyList())
                        val file = generateLocalPdfReport(context, "LifeOS $selectedPeriod Report", lines)
                        pdfStatus = if (file != null) "PDF saved to ${file.name}" else "Failed to generate PDF"
                    }) { Text("PDF") }
                }
                if (!pdfStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(pdfStatus ?: "", style = MaterialTheme.typography.labelSmall, color = StatusPositive)
                }
            }
        }

        if (!state.generatedReportText.isNullOrBlank()) {
            item {
                TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Gemini Executive Report", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text(state.generatedReportText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun NotificationsScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    var showAddReminder by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Notification Centre",
                subtitle = "${state.unreadNotificationsCount} unread alerts across all 12 categories",
                actionLabel = "Add Reminder",
                onAction = { showAddReminder = true }
            )
        }

        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Quiet Hours Mode", style = MaterialTheme.typography.titleSmall)
                        Text("Pause non-critical alerts during rest hours", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = state.profile.quietHoursEnabled,
                        onCheckedChange = {
                            viewModel.updateProfileSettings(mapOf("quietHoursEnabled" to it), "Quiet hours updated")
                        }
                    )
                }
            }
        }

        if (state.notifications.isEmpty()) {
            item {
                EmptyModuleCard(
                    icon = Icons.Default.NotificationsNone,
                    title = "All Caught Up",
                    description = "Create custom reminders for visa milestones, job follow-ups, bills, sleep schedules, or study sessions.",
                    actionLabel = "Create Reminder",
                    onAction = { showAddReminder = true }
                )
            }
        } else {
            items(state.notifications, key = { it.id }) { n ->
                TelemetryCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(n.category, if (n.read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
                                if (!n.read) StatusPill("UNREAD", StatusWarning)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(n.title, style = MaterialTheme.typography.titleSmall)
                            Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row {
                            IconButton(onClick = { viewModel.markNotificationRead(n.id, !n.read) }) {
                                Icon(if (n.read) Icons.Default.MarkEmailUnread else Icons.Default.DoneAll, contentDescription = "Toggle read")
                            }
                            IconButton(onClick = { viewModel.deleteItem("notifications", n.id, "Notification") }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete notification")
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showAddReminder) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Visa") }

        AlertDialog(
            onDismissRequest = { showAddReminder = false },
            title = { Text("Create Custom Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Reminder title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LifeOsConstants.NOTIFICATION_CATEGORIES.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && body.isNotBlank()) {
                        viewModel.addNotification(AppNotification(title = title, body = body, category = category, read = false, priority = "HIGH", scheduledForMs = System.currentTimeMillis() + 3_600_000L))
                        showAddReminder = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddReminder = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun SettingsScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val p = state.profile

    var workHrsText by remember(p.dailyWorkTargetMinutes) { mutableStateOf((p.dailyWorkTargetMinutes / 60).toString()) }
    var sleepHrsText by remember(p.dailySleepTargetMinutes) { mutableStateOf((p.dailySleepTargetMinutes / 60.0).toString()) }
    var wealthTargetText by remember(p.wealthTarget) { mutableStateOf(p.wealthTarget.toInt().toString()) }
    var emergencyText by remember(p.emergencyFundTarget) { mutableStateOf(p.emergencyFundTarget.toInt().toString()) }

    val widgetKeys = listOf(
        "performance" to "Performance Score",
        "visa" to "UK Visa Countdown",
        "tasks" to "Daily Tasks",
        "career" to "Career Readiness",
        "finance" to "Financial Overview",
        "fi" to "Net Worth & FI",
        "investments" to "Investment Portfolio",
        "education" to "Education & Learning",
        "work" to "Work Hours",
        "sleep" to "Sleep Routine",
        "jobs" to "Job Pipeline",
        "goals" to "Life Roadmap",
        "shopping" to "Shopping List",
        "travel" to "Travel Plans"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "Settings & Personalization", subtitle = "Theme, currency, targets, widgets & account security")
        }

        // Appearance & Currency
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Appearance & Currency", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Executive Dark Mode", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = p.darkMode, onCheckedChange = { viewModel.toggleDarkMode(it) }, modifier = Modifier.testTag("theme_dark_switch"))
                }
                Spacer(Modifier.height(10.dp))
                Text("Reporting Base Currency", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                ChoiceChipRow(LifeOsConstants.CURRENCIES, p.baseCurrency) { viewModel.updateBaseCurrency(it) }
            }
        }

        // Routine & FI Targets
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Personal Targets", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = workHrsText, onValueChange = { workHrsText = it }, label = { Text("Work hrs/day") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sleepHrsText, onValueChange = { sleepHrsText = it }, label = { Text("Sleep hrs/night") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = emergencyText, onValueChange = { emergencyText = it }, label = { Text("Emergency (${p.baseCurrency})") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = wealthTargetText, onValueChange = { wealthTargetText = it }, label = { Text("FI Target (${p.baseCurrency})") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = {
                    val wMins = ((workHrsText.toIntOrNull() ?: 8) * 60).coerceIn(60, 1440)
                    val sMins = ((sleepHrsText.toDoubleOrNull() ?: 7.5) * 60).toInt().coerceIn(180, 960)
                    val em = (emergencyText.toDoubleOrNull() ?: p.emergencyFundTarget).coerceAtLeast(0.0)
                    val wt = (wealthTargetText.toDoubleOrNull() ?: p.wealthTarget).coerceAtLeast(0.0)
                    viewModel.updateProfileSettings(
                        mapOf(
                            "dailyWorkTargetMinutes" to wMins,
                            "dailySleepTargetMinutes" to sMins,
                            "emergencyFundTarget" to em,
                            "wealthTarget" to wt
                        ),
                        "Targets updated"
                    )
                }) { Text("Save Targets") }
            }
        }

        // Dashboard Widget Customization
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Customize Dashboard Widgets", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                widgetKeys.forEach { (key, label) ->
                    val visible = !p.hiddenWidgets.contains(key)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = MaterialTheme.typography.bodySmall)
                        Switch(checked = visible, onCheckedChange = { viewModel.toggleWidgetVisibility(key) })
                    }
                }
            }
        }

        // Google Ecosystem & Account
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                Text("Google Account & Integrations", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("Signed in as: ${p.displayName}", style = MaterialTheme.typography.bodyMedium)
                if (p.email.isNotBlank()) {
                    Text(p.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Google Calendar quick-sync is active on Tasks, Education, Travel, Interviews, and Visa milestones. Cloud Firestore sync & Gemini AI Logic are provisioned and active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { signOutUser(credentialManager, scope) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
