package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.domain.LifeOsAnalyticsEngine
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.LifeOsUiState
import com.example.viewmodel.LifeOsViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: LifeOsUiState,
    viewModel: LifeOsViewModel,
    onNavigate: (LifeModule) -> Unit
) {
    val hidden = state.profile.hiddenWidgets.toSet()
    val fin = state.financialSummary
    val perf = state.performanceReport
    val visa = state.visaCountdown
    val priorities = state.todaysPriorities
    val base = state.profile.baseCurrency

    var showQuickTask by remember { mutableStateOf(false) }
    var showQuickExpense by remember { mutableStateOf(false) }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val todayLabel = remember {
        SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.UK).format(Date())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Greeting & Timeframe Selector
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = todayLabel.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$greeting, ${state.profile.displayName.substringBefore(" ")}",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardTimeframe.entries.forEach { tf ->
                        FilterChip(
                            selected = state.timeframe == tf,
                            onClick = { viewModel.setTimeframe(tf) },
                            label = { Text(tf.label) },
                            modifier = Modifier.testTag("timeframe_${tf.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 2. Quick-Add Command Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionChip(Icons.Default.AddTask, "Quick Task", "quick_add_task") { showQuickTask = true }
                QuickActionChip(Icons.Default.AttachMoney, "Log Expense", "quick_add_expense") { showQuickExpense = true }
                QuickActionChip(Icons.Default.ShowChart, "Investment", "quick_add_investment") { onNavigate(LifeModule.INVESTMENTS) }
                QuickActionChip(Icons.Default.Timer, "Work Timer", "quick_work_timer") { onNavigate(LifeModule.WORK_HOURS) }
                QuickActionChip(Icons.Default.Flag, "Life Goal", "quick_add_goal") { onNavigate(LifeModule.LIFE_GOALS) }
                QuickActionChip(Icons.Default.AutoAwesome, "Ask Gemini", "quick_ask_ai") { onNavigate(LifeModule.AI_ASSISTANT) }
            }
        }

        // 3. Hero Performance Score + UK Visa Countdown
        if (!hidden.contains("performance")) {
            item {
                TelemetryCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigate(LifeModule.MY_PERFORMANCE) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        PerformanceGauge(score = perf.overallScore, sizeDp = 104.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Performance Score", style = MaterialTheme.typography.titleLarge)
                                StatusPill(
                                    text = if (perf.overallScore != null) "${perf.activeWeightTotal}% active" else "Start logging",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = when {
                                    perf.overallScore == null -> "Log tasks, study hours, finances, work or sleep to compute your live weighted score. Missing data is never penalized."
                                    else -> "Strongest: ${perf.strongestCategory?.name ?: "—"} · Focus: ${perf.improvementCategory?.name ?: "—"}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "View methodology & heatmap ->",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // 4. UK Graduate Route Visa Countdown Banner
        if (!hidden.contains("visa")) {
            item {
                val urgencyColor = when (visa?.urgencyLevel) {
                    "CRITICAL" -> StatusDanger
                    "WARNING" -> StatusWarning
                    else -> MaterialTheme.colorScheme.tertiary
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(LifeModule.UK_VISA_TRACKER) }
                        .testTag("dashboard_visa_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = urgencyColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, urgencyColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = urgencyColor, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = visa?.visaType ?: "UK Graduate Route (PSW) Visa",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (visa != null) {
                                        "${visa.monthsRemaining}m ${visa.extraDays}d remaining · Next alert: ${visa.nextAlertMilestone ?: 0}d"
                                    } else {
                                        "Tap to enter issue & expiry dates for countdown alerts"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = visa?.daysRemaining?.toString() ?: "Set",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = urgencyColor
                            )
                            Text(
                                text = if (visa != null) "DAYS LEFT" else "EXPIRY",
                                style = MaterialTheme.typography.labelSmall,
                                color = urgencyColor
                            )
                        }
                    }
                }
            }
        }

        // 5. Today's Priorities
        item {
            TelemetryCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Today's Priorities",
                    subtitle = "Intelligently surfaced from deadlines, visa & high-impact goals",
                    actionLabel = "AI Plan",
                    onAction = { onNavigate(LifeModule.AI_ASSISTANT) }
                )
                Spacer(Modifier.height(8.dp))
                if (priorities.isEmpty()) {
                    Text(
                        text = "No overdue deadlines or urgent alerts right now. Add tasks, career milestones, or visa dates to populate Today's Priorities.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    priorities.forEachIndexed { idx, item ->
                        val color = when (item.urgency) {
                            "CRITICAL" -> StatusDanger
                            "HIGH" -> StatusWarning
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(item.module) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(color)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (idx < priorities.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        // 6. Core Telemetry Widget Grid (Covers all 19 Dashboard Widgets)
        item {
            SectionHeader(title = "Life Control Widgets", subtitle = "Tap any module to manage live records")
        }

        // Row A: Daily Tasks + Career Readiness
        item {
            val doneTasks = state.tasks.count { it.status == "DONE" }
            val overdueTasks = state.tasks.count { it.status != "DONE" && it.dueDateMs > 0 && it.dueDateMs < System.currentTimeMillis() }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!hidden.contains("tasks")) {
                    MetricWidgetCard(
                        icon = Icons.Default.CheckCircle,
                        title = "Daily Tasks",
                        value = if (state.tasks.isEmpty()) "0" else "$doneTasks/${state.tasks.size}",
                        caption = if (overdueTasks > 0) "$overdueTasks overdue" else "${state.tasks.size - doneTasks} pending",
                        accent = if (overdueTasks > 0) StatusDanger else StatusPositive,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.DAILY_TASKS) }
                    )
                }
                if (!hidden.contains("career")) {
                    MetricWidgetCard(
                        icon = Icons.Default.WorkspacePremium,
                        title = "Career Readiness",
                        value = state.careerReadinessPercent?.let { "$it%" } ?: "—",
                        caption = "${state.careerSkills.size} skills · ${state.careerGoals.size} goals",
                        accent = IndigoSecondaryDark,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.CAREER_READINESS) }
                    )
                }
            }
        }

        // Row B: Financial Overview + Financial Independence / Net Worth
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!hidden.contains("finance")) {
                    MetricWidgetCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "Finances (${state.timeframe.label})",
                        value = LifeOsAnalyticsEngine.formatMoney(fin.monthlyExpense, base),
                        caption = "Income ${LifeOsAnalyticsEngine.formatMoney(fin.monthlyIncome, base)} · Save ${fin.savingsRatePercent.roundToInt()}%",
                        accent = StatusPositive,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.FINANCES) }
                    )
                }
                if (!hidden.contains("fi")) {
                    val fiPct = if (state.profile.wealthTarget > 0) ((fin.estimatedNetWorth / state.profile.wealthTarget) * 100.0).coerceIn(0.0, 100.0).roundToInt() else 0
                    MetricWidgetCard(
                        icon = Icons.Default.Savings,
                        title = "Net Worth & FI",
                        value = LifeOsAnalyticsEngine.formatMoney(fin.estimatedNetWorth, base),
                        caption = "$fiPct% of FI target",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.FINANCIAL_INDEPENDENCE) }
                    )
                }
            }
        }

        // Row C: Investment Portfolio + Education & Learning
        item {
            val totalStudyHrs = state.courses.sumOf { it.studyHoursLogged }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!hidden.contains("investments")) {
                    MetricWidgetCard(
                        icon = Icons.Default.CandlestickChart,
                        title = "Investments",
                        value = LifeOsAnalyticsEngine.formatMoney(fin.investmentPortfolioValue, base),
                        caption = "${state.investments.size} holdings (CSE/US/UK)",
                        accent = if (fin.investmentUnrealisedPnl >= 0) StatusPositive else StatusDanger,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.INVESTMENTS) }
                    )
                }
                if (!hidden.contains("education")) {
                    MetricWidgetCard(
                        icon = Icons.Default.School,
                        title = "Education",
                        value = "${String.format(Locale.UK, "%.1f", totalStudyHrs)}h",
                        caption = "${state.courses.count { it.status == "IN_PROGRESS" }} active · ${state.courses.count { it.certified }} certs",
                        accent = StatusInfo,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.EDUCATION) }
                    )
                }
            }
        }

        // Row D: Working Hours + Sleep Duration
        item {
            val totalWorkMins = state.workSessions.take(7).sumOf { it.durationMinutes }
            val avgSleepMins = if (state.sleepRecords.isNotEmpty()) state.sleepRecords.take(7).map { it.durationMinutes }.average().roundToInt() else 0
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!hidden.contains("work")) {
                    MetricWidgetCard(
                        icon = Icons.Default.Schedule,
                        title = "Work Hours",
                        value = if (state.workTimer.running) "LIVE" else LifeOsAnalyticsEngine.formatHoursMinutes(totalWorkMins),
                        caption = "${state.workSessions.size} sessions logged",
                        accent = StatusWarning,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.WORK_HOURS) }
                    )
                }
                if (!hidden.contains("sleep")) {
                    MetricWidgetCard(
                        icon = Icons.Default.Bedtime,
                        title = "Sleep Routine",
                        value = if (avgSleepMins > 0) LifeOsAnalyticsEngine.formatHoursMinutes(avgSleepMins) else "—",
                        caption = "${state.sleepRecords.size} nights · Target ${LifeOsAnalyticsEngine.formatHoursMinutes(state.profile.dailySleepTargetMinutes)}",
                        accent = StatusPurple,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.SLEEP_TRACKER) }
                    )
                }
            }
        }

        // Row E: Job Applications & Discovery + Life Goals
        item {
            val interviews = state.jobApplications.count { it.stage.contains("INTERVIEW") }
            val discovered = state.jobApplications.count { it.stage == "DISCOVERED" }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!hidden.contains("jobs")) {
                    MetricWidgetCard(
                        icon = Icons.Default.Work,
                        title = "Job Pipeline",
                        value = "${state.jobApplications.size}",
                        caption = "$interviews interviews · $discovered discovered",
                        accent = IndigoSecondaryDark,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.JOB_APPLICATIONS) }
                    )
                }
                if (!hidden.contains("goals")) {
                    val avgGoal = if (state.lifeGoals.isNotEmpty()) state.lifeGoals.map { it.progressPercent }.average().roundToInt() else 0
                    MetricWidgetCard(
                        icon = Icons.Default.Flag,
                        title = "Life Roadmap",
                        value = if (state.lifeGoals.isEmpty()) "0" else "$avgGoal%",
                        caption = "${state.lifeGoals.size} goals · ${state.lifeGoals.count { it.status == "COMPLETED" }} done",
                        accent = StatusPositive,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.LIFE_GOALS) }
                    )
                }
            }
        }

        // Row F: Shopping + Travel + Notifications
        item {
            val nextTrip = state.travelPlans.firstOrNull { it.departureDateMs >= System.currentTimeMillis() }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!hidden.contains("shopping")) {
                    val pendingShop = state.shoppingItems.count { !it.purchased }
                    MetricWidgetCard(
                        icon = Icons.Default.ShoppingBag,
                        title = "Shopping List",
                        value = "$pendingShop",
                        caption = "items to buy",
                        accent = StatusWarning,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.SHOPPING) }
                    )
                }
                if (!hidden.contains("travel")) {
                    MetricWidgetCard(
                        icon = Icons.Default.FlightTakeoff,
                        title = "Travel Plans",
                        value = nextTrip?.destination?.take(10) ?: "${state.travelPlans.size}",
                        caption = nextTrip?.let { LifeOsAnalyticsEngine.formatDate(it.departureDateMs) } ?: "No upcoming trips",
                        accent = StatusInfo,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(LifeModule.TRAVEL) }
                    )
                }
            }
        }

        // AI Executive Assistant Shortcut Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onNavigate(LifeModule.AI_ASSISTANT) }
                    .testTag("dashboard_ai_banner"),
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gemini Personal Assistant", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Ask about your net worth, CSE investments, career readiness, sleep consistency, or today's focus.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    // Quick Add Task Dialog
    if (showQuickTask) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("CAREER") }
        var priority by remember { mutableStateOf("HIGH") }
        AlertDialog(
            onDismissRequest = { showQuickTask = false },
            title = { Text("Quick Add Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Task title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("quick_task_title_input")
                    )
                    Text("Priority", style = MaterialTheme.typography.labelMedium)
                    ChoiceChipRow(LifeOsConstants.TASK_PRIORITIES, priority) { priority = it }
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LifeOsConstants.TASK_CATEGORIES.forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            viewModel.addTask(TaskItem(title = title, category = category, priority = priority, status = "TODO", dueDateMs = System.currentTimeMillis() + 86_400_000L))
                            showQuickTask = false
                        }
                    },
                    modifier = Modifier.testTag("quick_task_save_button")
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showQuickTask = false }) { Text("Cancel") } }
        )
    }

    // Quick Add Expense Dialog
    if (showQuickExpense) {
        var title by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Food") }
        AlertDialog(
            onDismissRequest = { showQuickExpense = false },
            title = { Text("Quick Log Expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("Amount ($base)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountText.toDoubleOrNull()
                    if (title.isNotBlank() && amt != null && amt > 0.0) {
                        viewModel.addTransaction(
                            FinanceTransaction(
                                txType = "EXPENSE",
                                title = title,
                                category = category.ifBlank { "General" },
                                amount = amt,
                                currency = base,
                                dateMs = System.currentTimeMillis()
                            )
                        )
                        showQuickExpense = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showQuickExpense = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun QuickActionChip(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun MetricWidgetCard(
    icon: ImageVector,
    title: String,
    value: String,
    caption: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    TelemetryCard(modifier = modifier, onClick = onClick, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
