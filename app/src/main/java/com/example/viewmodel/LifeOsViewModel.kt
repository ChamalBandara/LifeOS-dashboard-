package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.domain.FinancialSummary
import com.example.domain.LifeOsAnalyticsEngine
import com.example.domain.PerformanceReport
import com.example.domain.PriorityItem
import com.example.domain.VisaCountdown
import com.example.firebase.AiAssistantService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "LifeOsViewModel"

data class WorkTimerState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val onBreak: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val breakSeconds: Long = 0L,
    val sessionTitle: String = "Deep Work Session",
    val sessionCategory: String = "DevSecOps",
    val startedAtMs: Long = 0L
)

data class LifeOsUiState(
    val loading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val profile: UserProfile = UserProfile(),
    val tasks: List<TaskItem> = emptyList(),
    val workSessions: List<WorkSession> = emptyList(),
    val sleepRecords: List<SleepRecord> = emptyList(),
    val shoppingItems: List<ShoppingItem> = emptyList(),
    val travelPlans: List<TravelPlan> = emptyList(),
    val careerGoals: List<CareerGoal> = emptyList(),
    val careerSkills: List<CareerSkill> = emptyList(),
    val courses: List<CourseItem> = emptyList(),
    val lifeGoals: List<LifeGoal> = emptyList(),
    val transactions: List<FinanceTransaction> = emptyList(),
    val netWorthItems: List<NetWorthItem> = emptyList(),
    val investments: List<InvestmentHolding> = emptyList(),
    val jobApplications: List<JobApplication> = emptyList(),
    val visaRecords: List<VisaRecord> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val timeframe: DashboardTimeframe = DashboardTimeframe.MONTHLY,
    val workTimer: WorkTimerState = WorkTimerState(),
    val chatMessages: List<ChatMessage> = emptyList(),
    val aiStreaming: Boolean = false,
    val aiError: String? = null,
    val generatedReportText: String? = null,
    val generatingReport: Boolean = false
) {
    val financialSummary: FinancialSummary
        get() = LifeOsAnalyticsEngine.calculateFinancialSummary(
            profile = profile,
            transactions = transactions,
            netWorthItems = netWorthItems,
            investments = investments,
            windowDays = timeframe.daysWindow
        )

    val performanceReport: PerformanceReport
        get() = LifeOsAnalyticsEngine.calculatePerformanceReport(
            profile = profile,
            tasks = tasks,
            workSessions = workSessions,
            sleepRecords = sleepRecords,
            careerGoals = careerGoals,
            careerSkills = careerSkills,
            courses = courses,
            lifeGoals = lifeGoals,
            finance = financialSummary,
            hasTransactions = transactions.isNotEmpty()
        )

    val primaryVisa: VisaRecord?
        get() = visaRecords.firstOrNull()

    val visaCountdown: VisaCountdown?
        get() = LifeOsAnalyticsEngine.calculateVisaCountdown(primaryVisa)

    val careerReadinessPercent: Int?
        get() = LifeOsAnalyticsEngine.calculateCareerReadiness(careerSkills)

    val todaysPriorities: List<PriorityItem>
        get() = LifeOsAnalyticsEngine.computeTodaysPriorities(
            tasks = tasks,
            jobs = jobApplications,
            visa = visaCountdown,
            lifeGoals = lifeGoals
        )

    val unreadNotificationsCount: Int
        get() = notifications.count { !it.read }
}

class LifeOsViewModel(
    private val repository: LifeOsRepository,
    private val aiService: AiAssistantService,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String
) : ViewModel() {

    private val _state = MutableStateFlow(LifeOsUiState())
    val state: StateFlow<LifeOsUiState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var aiJob: Job? = null

    init {
        bootstrapAndObserve()
    }

    private fun <T> Flow<T>.collectSafely(
        label: String,
        onValue: (T) -> Unit
    ) {
        viewModelScope.launch {
            this@collectSafely
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "Error observing $label", root)
                    _state.update {
                        it.copy(
                            loading = false,
                            errorMessage = root.message ?: "Failed to sync $label"
                        )
                    }
                }
                .collect { value ->
                    onValue(value)
                }
        }
    }

    private fun bootstrapAndObserve() {
        viewModelScope.launch {
            val initResult = repository.ensureUserProfile(currentUserId, userDisplayName, userEmail)
            if (initResult.isFailure) {
                _state.update {
                    it.copy(
                        loading = false,
                        errorMessage = initResult.exceptionOrNull()?.localizedMessage ?: "Failed to initialize profile"
                    )
                }
            }
        }

        repository.observeProfile(currentUserId).collectSafely("profile") { profile ->
            _state.update {
                it.copy(
                    loading = false,
                    profile = profile ?: it.profile.copy(
                        userId = currentUserId,
                        displayName = userDisplayName.ifBlank { "LifeOS User" },
                        email = userEmail
                    )
                )
            }
        }
        repository.observeTasks(currentUserId).collectSafely("tasks") { list ->
            _state.update { it.copy(tasks = list.sortedByDescending { item -> item.createdAt?.seconds ?: 0L }) }
        }
        repository.observeWorkSessions(currentUserId).collectSafely("workSessions") { list ->
            _state.update { it.copy(workSessions = list.sortedByDescending { item -> item.startTimeMs }) }
        }
        repository.observeSleepRecords(currentUserId).collectSafely("sleepRecords") { list ->
            _state.update { it.copy(sleepRecords = list.sortedByDescending { item -> item.dateLabel }) }
        }
        repository.observeShoppingItems(currentUserId).collectSafely("shoppingItems") { list ->
            _state.update { it.copy(shoppingItems = list.sortedBy { item -> item.purchased }) }
        }
        repository.observeTravelPlans(currentUserId).collectSafely("travelPlans") { list ->
            _state.update { it.copy(travelPlans = list.sortedBy { item -> item.departureDateMs }) }
        }
        repository.observeCareerGoals(currentUserId).collectSafely("careerGoals") { list ->
            _state.update { it.copy(careerGoals = list.sortedByDescending { item -> item.createdAt?.seconds ?: 0L }) }
        }
        repository.observeCareerSkills(currentUserId).collectSafely("careerSkills") { list ->
            _state.update { it.copy(careerSkills = list.sortedBy { item -> item.name }) }
        }
        repository.observeCourses(currentUserId).collectSafely("courses") { list ->
            _state.update { it.copy(courses = list.sortedByDescending { item -> item.createdAt?.seconds ?: 0L }) }
        }
        repository.observeLifeGoals(currentUserId).collectSafely("lifeGoals") { list ->
            _state.update { it.copy(lifeGoals = list.sortedByDescending { item -> item.createdAt?.seconds ?: 0L }) }
        }
        repository.observeTransactions(currentUserId).collectSafely("transactions") { list ->
            _state.update { it.copy(transactions = list.sortedByDescending { item -> item.dateMs }) }
        }
        repository.observeNetWorthItems(currentUserId).collectSafely("netWorthItems") { list ->
            _state.update { it.copy(netWorthItems = list.sortedByDescending { item -> item.recordedDateMs }) }
        }
        repository.observeInvestments(currentUserId).collectSafely("investments") { list ->
            _state.update { it.copy(investments = list.sortedBy { item -> item.exchange + item.ticker }) }
        }
        repository.observeJobApplications(currentUserId).collectSafely("jobApplications") { list ->
            _state.update { it.copy(jobApplications = list.sortedByDescending { item -> item.createdAt?.seconds ?: 0L }) }
        }
        repository.observeVisaRecords(currentUserId).collectSafely("visaRecords") { list ->
            _state.update { it.copy(visaRecords = list) }
        }
        repository.observeNotifications(currentUserId).collectSafely("notifications") { list ->
            _state.update { it.copy(notifications = list.sortedByDescending { item -> item.createdAt?.seconds ?: 0L }) }
        }
    }

    fun clearSnackbar() {
        _state.update { it.copy(snackbarMessage = null) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun setTimeframe(timeframe: DashboardTimeframe) {
        _state.update { it.copy(timeframe = timeframe) }
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val result = block()
            if (result.isSuccess) {
                _state.update { it.copy(snackbarMessage = successMessage) }
            } else {
                val msg = result.exceptionOrNull()?.localizedMessage ?: "Operation failed"
                _state.update { it.copy(snackbarMessage = "Error: $msg") }
            }
        }
    }

    // --- PROFILE & SETTINGS ---
    fun toggleDarkMode(darkMode: Boolean) = runMutation("Theme updated") {
        repository.updateProfile(currentUserId, mapOf("darkMode" to darkMode))
    }

    fun updateBaseCurrency(currency: String) = runMutation("Base currency set to $currency") {
        repository.updateProfile(currentUserId, mapOf("baseCurrency" to currency))
    }

    fun updateProfileSettings(updates: Map<String, Any>, message: String = "Settings saved") =
        runMutation(message) { repository.updateProfile(currentUserId, updates) }

    fun toggleWidgetVisibility(widgetKey: String) {
        val current = _state.value.profile.hiddenWidgets.toMutableList()
        if (current.contains(widgetKey)) current.remove(widgetKey) else current.add(widgetKey)
        runMutation("Dashboard layout updated") {
            repository.updateProfile(currentUserId, mapOf("hiddenWidgets" to current.take(25)))
        }
    }

    // --- TASKS ---
    fun addTask(task: TaskItem) = runMutation("Task added") {
        repository.addTask(currentUserId, task)
    }

    fun updateTaskStatus(taskId: String, status: String) = runMutation("Task moved to $status") {
        repository.updateTaskStatus(currentUserId, taskId, status)
    }

    fun markTaskCalendarSynced(taskId: String) = runMutation("Marked synced to Calendar") {
        repository.markTaskCalendarSynced(currentUserId, taskId)
    }

    fun deleteItem(collection: String, docId: String, label: String = "Item") =
        runMutation("$label deleted") { repository.deleteDoc(currentUserId, collection, docId) }

    // --- WORK TIMER & SESSIONS ---
    fun updateTimerMeta(title: String, category: String) {
        _state.update {
            it.copy(workTimer = it.workTimer.copy(sessionTitle = title, sessionCategory = category))
        }
    }

    fun startOrResumeTimer() {
        val current = _state.value.workTimer
        if (current.running && !current.paused && !current.onBreak) return
        val startMs = if (current.startedAtMs == 0L) System.currentTimeMillis() else current.startedAtMs
        _state.update {
            it.copy(workTimer = current.copy(running = true, paused = false, onBreak = false, startedAtMs = startMs))
        }
        startTicker()
    }

    fun pauseTimer() {
        _state.update { it.copy(workTimer = it.workTimer.copy(paused = true, onBreak = false)) }
    }

    fun toggleBreakTimer() {
        val current = _state.value.workTimer
        if (!current.running) return
        _state.update {
            it.copy(workTimer = current.copy(onBreak = !current.onBreak, paused = false))
        }
        startTicker()
    }

    fun stopAndSaveTimer() {
        timerJob?.cancel()
        val t = _state.value.workTimer
        val mins = (t.elapsedSeconds / 60L).toInt().coerceAtLeast(1)
        val breakMins = (t.breakSeconds / 60L).toInt()
        val now = System.currentTimeMillis()
        val session = WorkSession(
            title = t.sessionTitle.ifBlank { "Work Session" },
            category = t.sessionCategory.ifBlank { "Deep Work" },
            startTimeMs = if (t.startedAtMs > 0L) t.startedAtMs else now - mins * 60_000L,
            endTimeMs = now,
            durationMinutes = mins,
            breakMinutes = breakMins,
            notes = "Recorded via LifeOS live work timer"
        )
        _state.update { it.copy(workTimer = WorkTimerState()) }
        addWorkSession(session)
    }

    private fun startTicker() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _state.update { st ->
                    val wt = st.workTimer
                    if (!wt.running || wt.paused) st
                    else if (wt.onBreak) st.copy(workTimer = wt.copy(breakSeconds = wt.breakSeconds + 1))
                    else st.copy(workTimer = wt.copy(elapsedSeconds = wt.elapsedSeconds + 1))
                }
            }
        }
    }

    fun addWorkSession(session: WorkSession) = runMutation("Work session saved") {
        repository.addWorkSession(currentUserId, session)
    }

    // --- SLEEP ---
    fun addSleepRecord(record: SleepRecord) = runMutation("Sleep log saved") {
        repository.addSleepRecord(currentUserId, record)
    }

    // --- SHOPPING ---
    fun addShoppingItem(item: ShoppingItem) = runMutation("Shopping item added") {
        repository.addShoppingItem(currentUserId, item)
    }

    fun toggleShoppingPurchased(item: ShoppingItem, actualPrice: Double) = runMutation(
        if (!item.purchased) "Marked purchased" else "Moved back to list"
    ) {
        repository.toggleShoppingPurchased(currentUserId, item.id, !item.purchased, actualPrice)
    }

    // --- TRAVEL ---
    fun addTravelPlan(plan: TravelPlan) = runMutation("Travel plan saved") {
        repository.addTravelPlan(currentUserId, plan)
    }

    // --- CAREER & EDUCATION ---
    fun addCareerGoal(goal: CareerGoal) = runMutation("Career goal saved") {
        repository.addCareerGoal(currentUserId, goal)
    }

    fun updateCareerGoalProgress(goalId: String, progress: Int) {
        val status = if (progress >= 100) "COMPLETED" else "ACTIVE"
        runMutation("Career goal updated") {
            repository.updateCareerGoalProgress(currentUserId, goalId, progress, status)
        }
    }

    fun addCareerSkill(skill: CareerSkill) = runMutation("Skill added to readiness tracker") {
        repository.addCareerSkill(currentUserId, skill)
    }

    fun updateCareerSkill(skillId: String, proficiency: Int) {
        val status = when {
            proficiency >= 80 -> "ACHIEVED"
            proficiency >= 40 -> "LEARNING"
            else -> "NEEDS_IMPROVEMENT"
        }
        runMutation("Skill proficiency updated") {
            repository.updateCareerSkill(currentUserId, skillId, proficiency, status)
        }
    }

    fun addCourse(course: CourseItem) = runMutation("Course added") {
        repository.addCourse(currentUserId, course)
    }

    fun updateCourseProgress(course: CourseItem, completedLessons: Int, studyHours: Double, certified: Boolean) {
        val status = when {
            completedLessons >= course.totalLessons -> "COMPLETED"
            completedLessons > 0 || studyHours > 0 -> "IN_PROGRESS"
            else -> "PENDING"
        }
        runMutation("Learning progress updated") {
            repository.updateCourseProgress(currentUserId, course.id, completedLessons, studyHours, status, certified)
        }
    }

    // --- LIFE GOALS ---
    fun addLifeGoal(goal: LifeGoal) = runMutation("Life goal added to roadmap") {
        repository.addLifeGoal(currentUserId, goal)
    }

    fun updateLifeGoalProgress(goalId: String, progress: Int) {
        val status = if (progress >= 100) "COMPLETED" else "ACTIVE"
        runMutation("Milestone progress updated") {
            repository.updateLifeGoalProgress(currentUserId, goalId, progress, status)
        }
    }

    // --- FINANCES & FI & INVESTMENTS ---
    fun addTransaction(tx: FinanceTransaction) = runMutation("Financial record saved") {
        repository.addTransaction(currentUserId, tx)
    }

    fun addNetWorthItem(item: NetWorthItem) = runMutation("Net worth item saved") {
        repository.addNetWorthItem(currentUserId, item)
    }

    fun recordNetWorthSnapshot() {
        val fin = _state.value.financialSummary
        val snapshot = NetWorthItem(
            itemType = "SNAPSHOT",
            name = "Net Worth Snapshot (${LifeOsAnalyticsEngine.formatDate(System.currentTimeMillis())})",
            category = "Snapshot",
            amount = fin.estimatedNetWorth,
            currency = fin.baseCurrency,
            recordedDateMs = System.currentTimeMillis(),
            notes = "Assets: ${LifeOsAnalyticsEngine.formatMoney(fin.totalAssets, fin.baseCurrency)}, Liabilities: ${LifeOsAnalyticsEngine.formatMoney(fin.totalLiabilities, fin.baseCurrency)}"
        )
        addNetWorthItem(snapshot)
    }

    fun addInvestment(holding: InvestmentHolding) = runMutation("Investment recorded") {
        repository.addInvestment(currentUserId, holding)
    }

    fun updateInvestmentPrice(id: String, currentPrice: Double, source: String, dividends: Double) =
        runMutation("Market valuation updated") {
            repository.updateInvestmentPrice(currentUserId, id, currentPrice, source, dividends)
        }

    // --- JOBS ---
    fun addJobApplication(app: JobApplication) = runMutation("Job record saved") {
        repository.addJobApplication(currentUserId, app)
    }

    fun moveJobStage(app: JobApplication, newStage: String) {
        val stamp = LifeOsAnalyticsEngine.formatDate(System.currentTimeMillis())
        val entry = "$stamp: ${app.stage} -> $newStage"
        val history = if (app.stageHistory.isBlank()) entry else "${app.stageHistory}\n$entry"
        runMutation("Application moved to ${newStage.replace("_", " ")}") {
            repository.updateJobStage(currentUserId, app.id, newStage, history)
        }
    }

    // --- UK VISA ---
    fun saveVisaRecord(record: VisaRecord) = runMutation("UK Visa details saved") {
        repository.saveVisaRecord(currentUserId, record)
    }

    // --- NOTIFICATIONS ---
    fun addNotification(notification: AppNotification) = runMutation("Reminder created") {
        repository.addNotification(currentUserId, notification)
    }

    fun markNotificationRead(id: String, read: Boolean) = runMutation(
        if (read) "Marked read" else "Marked unread"
    ) {
        repository.markNotificationRead(currentUserId, id, read)
    }

    // --- AI PERSONAL ASSISTANT (GEMINI VIA FIREBASE AI LOGIC) ---
    fun askAiAssistant(question: String) {
        if (question.isBlank() || _state.value.aiStreaming) return
        val userMsg = ChatMessage(id = UUID.randomUUID().toString(), role = "user", text = question.trim())
        val modelMsgId = UUID.randomUUID().toString()
        val s = _state.value
        val contextSnapshot = LifeOsAnalyticsEngine.buildLiveAiContext(
            profile = s.profile,
            perf = s.performanceReport,
            finance = s.financialSummary,
            visa = s.visaCountdown,
            tasks = s.tasks,
            workSessions = s.workSessions,
            sleepRecords = s.sleepRecords,
            careerGoals = s.careerGoals,
            careerSkills = s.careerSkills,
            courses = s.courses,
            lifeGoals = s.lifeGoals,
            investments = s.investments,
            jobs = s.jobApplications,
            shopping = s.shoppingItems,
            travels = s.travelPlans
        )

        _state.update {
            it.copy(
                chatMessages = it.chatMessages + userMsg + ChatMessage(id = modelMsgId, role = "model", text = ""),
                aiStreaming = true,
                aiError = null
            )
        }

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                aiService.streamAnswer(question.trim(), contextSnapshot).collect { partial ->
                    _state.update { st ->
                        val updated = st.chatMessages.map { msg ->
                            if (msg.id == modelMsgId) msg.copy(text = partial) else msg
                        }
                        st.copy(chatMessages = updated)
                    }
                }
                _state.update { st ->
                    val updated = st.chatMessages.map { msg ->
                        if (msg.id == modelMsgId && question.lowercase().contains("focus")) {
                            msg.copy(suggestedTaskTitle = "Review today's AI-prioritized action plan")
                        } else msg
                    }
                    st.copy(chatMessages = updated, aiStreaming = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI assistant failed", e)
                _state.update { st ->
                    val cleaned = st.chatMessages.filterNot { it.id == modelMsgId && it.text.isBlank() }
                    st.copy(
                        chatMessages = cleaned,
                        aiStreaming = false,
                        aiError = e.localizedMessage ?: "Gemini AI failed to respond."
                    )
                }
            }
        }
    }

    fun generateAiExecutiveReport(periodLabel: String) {
        if (_state.value.generatingReport) return
        val s = _state.value
        val contextSnapshot = LifeOsAnalyticsEngine.buildLiveAiContext(
            profile = s.profile,
            perf = s.performanceReport,
            finance = s.financialSummary,
            visa = s.visaCountdown,
            tasks = s.tasks,
            workSessions = s.workSessions,
            sleepRecords = s.sleepRecords,
            careerGoals = s.careerGoals,
            careerSkills = s.careerSkills,
            courses = s.courses,
            lifeGoals = s.lifeGoals,
            investments = s.investments,
            jobs = s.jobApplications,
            shopping = s.shoppingItems,
            travels = s.travelPlans
        )
        viewModelScope.launch {
            _state.update { it.copy(generatingReport = true, aiError = null) }
            val result = aiService.generateReport(periodLabel, contextSnapshot)
            if (result.isSuccess) {
                _state.update {
                    it.copy(
                        generatingReport = false,
                        generatedReportText = result.getOrNull(),
                        snackbarMessage = "$periodLabel AI report ready"
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        generatingReport = false,
                        aiError = result.exceptionOrNull()?.localizedMessage ?: "Failed to generate report"
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        aiJob?.cancel()
    }
}
