package com.example.domain

import com.example.data.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CategoryScore(
    val name: String,
    val weight: Int,
    val score: Double?, // null = insufficient data (never penalized!)
    val summary: String,
    val insufficientData: Boolean
)

data class PerformanceReport(
    val overallScore: Int?, // null if no category has recorded data yet
    val activeWeightTotal: Int,
    val categories: List<CategoryScore>,
    val strongestCategory: CategoryScore?,
    val improvementCategory: CategoryScore?
)

data class PriorityItem(
    val title: String,
    val subtitle: String,
    val urgency: String, // CRITICAL, HIGH, NORMAL
    val module: LifeModule
)

data class FinancialSummary(
    val baseCurrency: String,
    val monthlyIncome: Double,
    val monthlyExpense: Double,
    val monthlySavings: Double,
    val monthlyBudgetLimit: Double,
    val remainingBudget: Double,
    val savingsRatePercent: Double,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val investmentPortfolioValue: Double,
    val investmentCostBasis: Double,
    val investmentUnrealisedPnl: Double,
    val investmentRealisedPnl: Double,
    val totalDividends: Double,
    val estimatedNetWorth: Double
)

data class VisaCountdown(
    val visaType: String,
    val daysRemaining: Long,
    val monthsRemaining: Long,
    val extraDays: Long,
    val passportDaysRemaining: Long?,
    val nextAlertMilestone: Int?,
    val urgencyLevel: String
)

object LifeOsAnalyticsEngine {

    // Transparent reference FX rates relative to GBP for multi-currency reporting (GBP / USD / LKR)
    // Clearly labeled in UI as reference conversion rates.
    private val ratesToGbp = mapOf(
        "GBP" to 1.0,
        "USD" to 0.79,
        "LKR" to 0.00265
    )

    fun convertCurrency(amount: Double, fromCurrency: String, toCurrency: String): Double {
        if (fromCurrency == toCurrency) return amount
        val inGbp = amount * (ratesToGbp[fromCurrency] ?: 1.0)
        val targetRate = ratesToGbp[toCurrency] ?: 1.0
        return if (targetRate == 0.0) inGbp else inGbp / targetRate
    }

    fun currencySymbol(currency: String): String = when (currency) {
        "GBP" -> "£"
        "USD" -> "$"
        "LKR" -> "LKR "
        else -> "$currency "
    }

    fun formatMoney(amount: Double, currency: String): String {
        val sym = currencySymbol(currency)
        val sign = if (amount < 0) "-" else ""
        return String.format(Locale.UK, "%s%s%,.2f", sign, sym, abs(amount))
    }

    fun formatDate(epochMs: Long): String {
        if (epochMs <= 0L) return "Not set"
        return SimpleDateFormat("dd MMM yyyy", Locale.UK).format(Date(epochMs))
    }

    fun formatHoursMinutes(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return "${h}h ${m}m"
    }

    fun calculateCareerReadiness(skills: List<CareerSkill>): Int? {
        if (skills.isEmpty()) return null
        val avg = skills.map {
            val target = max(1, it.targetProficiency)
            min(100.0, (it.currentProficiency.toDouble() / target.toDouble()) * 100.0)
        }.average()
        return avg.roundToInt().coerceIn(0, 100)
    }

    fun calculateFinancialSummary(
        profile: UserProfile,
        transactions: List<FinanceTransaction>,
        netWorthItems: List<NetWorthItem>,
        investments: List<InvestmentHolding>,
        windowDays: Long = 30L
    ): FinancialSummary {
        val base = profile.baseCurrency
        val cutoffMs = System.currentTimeMillis() - windowDays * 86_400_000L
        val recent = transactions.filter { it.dateMs == 0L || it.dateMs >= cutoffMs }

        val income = recent.filter { it.txType == "INCOME" }
            .sumOf { convertCurrency(it.amount, it.currency, base) }
        val expense = recent.filter { it.txType == "EXPENSE" }
            .sumOf { convertCurrency(it.amount, it.currency, base) }
        val explicitSavings = recent.filter { it.txType == "SAVING" }
            .sumOf { convertCurrency(it.amount, it.currency, base) }
        val budgetLimit = transactions.filter { it.txType == "BUDGET" }
            .sumOf { convertCurrency(it.amount, it.currency, base) }

        val netSavings = if (explicitSavings > 0) explicitSavings else max(0.0, income - expense)
        val savingsRate = if (income > 0) ((income - expense) / income * 100.0).coerceIn(-100.0, 100.0) else 0.0
        val remainingBudget = if (budgetLimit > 0) budgetLimit - expense else (income - expense)

        val invValue = investments.sumOf {
            convertCurrency(it.shares * it.currentPrice, it.currency, base)
        }
        val invCost = investments.sumOf {
            convertCurrency(it.shares * it.averageBuyPrice + it.transactionFees, it.currency, base)
        }
        val invRealised = investments.sumOf { convertCurrency(it.realisedPnl, it.currency, base) }
        val invDividends = investments.sumOf { convertCurrency(it.dividendsReceived, it.currency, base) }

        val manualAssets = netWorthItems.filter { it.itemType == "ASSET" }
            .sumOf { convertCurrency(it.amount, it.currency, base) }
        val totalLiabilities = netWorthItems.filter { it.itemType == "LIABILITY" }
            .sumOf { convertCurrency(it.amount, it.currency, base) }

        val totalAssets = manualAssets + invValue
        val netWorth = totalAssets - totalLiabilities

        return FinancialSummary(
            baseCurrency = base,
            monthlyIncome = income,
            monthlyExpense = expense,
            monthlySavings = netSavings,
            monthlyBudgetLimit = budgetLimit,
            remainingBudget = remainingBudget,
            savingsRatePercent = savingsRate,
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            investmentPortfolioValue = invValue,
            investmentCostBasis = invCost,
            investmentUnrealisedPnl = invValue - invCost,
            investmentRealisedPnl = invRealised,
            totalDividends = invDividends,
            estimatedNetWorth = netWorth
        )
    }

    fun calculatePerformanceReport(
        profile: UserProfile,
        tasks: List<TaskItem>,
        workSessions: List<WorkSession>,
        sleepRecords: List<SleepRecord>,
        careerGoals: List<CareerGoal>,
        careerSkills: List<CareerSkill>,
        courses: List<CourseItem>,
        lifeGoals: List<LifeGoal>,
        finance: FinancialSummary,
        hasTransactions: Boolean
    ): PerformanceReport {
        // 1. Career development
        val careerScore: CategoryScore = if (careerGoals.isEmpty() && careerSkills.isEmpty()) {
            CategoryScore("Career Development", profile.careerWeight, null, "No career goals or skills logged yet", true)
        } else {
            val goalAvg = if (careerGoals.isNotEmpty()) careerGoals.map { it.progressPercent.toDouble() }.average() else null
            val readiness = calculateCareerReadiness(careerSkills)?.toDouble()
            val combined = listOfNotNull(goalAvg, readiness).average()
            CategoryScore(
                "Career Development",
                profile.careerWeight,
                combined,
                "${careerGoals.size} goals · Readiness ${readiness?.roundToInt() ?: 0}%",
                false
            )
        }

        // 2. Education & learning
        val eduScore: CategoryScore = if (courses.isEmpty()) {
            CategoryScore("Education & Learning", profile.educationWeight, null, "No courses logged yet", true)
        } else {
            val avgCompletion = courses.map {
                min(100.0, it.completedLessons.toDouble() / max(1, it.totalLessons) * 100.0)
            }.average()
            val totalHours = courses.sumOf { it.studyHoursLogged }
            CategoryScore(
                "Education & Learning",
                profile.educationWeight,
                avgCompletion,
                "${courses.size} courses · ${String.format(Locale.UK, "%.1f", totalHours)}h studied",
                false
            )
        }

        // 3. Daily productivity
        val prodScore: CategoryScore = if (tasks.isEmpty()) {
            CategoryScore("Daily Productivity", profile.productivityWeight, null, "No tasks logged yet", true)
        } else {
            val done = tasks.count { it.status == "DONE" }
            val pct = (done.toDouble() / tasks.size.toDouble()) * 100.0
            CategoryScore(
                "Daily Productivity",
                profile.productivityWeight,
                pct,
                "$done of ${tasks.size} tasks completed",
                false
            )
        }

        // 4. Financial discipline
        val finScore: CategoryScore = if (!hasTransactions) {
            CategoryScore("Financial Discipline", profile.financeWeight, null, "No income/expense records yet", true)
        } else {
            val budgetRatioScore = when {
                finance.monthlyBudgetLimit > 0 -> {
                    val overRatio = finance.monthlyExpense / finance.monthlyBudgetLimit
                    when {
                        overRatio <= 0.85 -> 95.0
                        overRatio <= 1.0 -> 82.0
                        overRatio <= 1.15 -> 60.0
                        else -> 40.0
                    }
                }
                finance.monthlyIncome > 0 -> (50.0 + finance.savingsRatePercent).coerceIn(20.0, 100.0)
                else -> 50.0
            }
            CategoryScore(
                "Financial Discipline",
                profile.financeWeight,
                budgetRatioScore,
                "Savings rate ${String.format(Locale.UK, "%.1f", finance.savingsRatePercent)}%",
                false
            )
        }

        // 5. Work & time management
        val workScore: CategoryScore = if (workSessions.isEmpty()) {
            CategoryScore("Work & Time Management", profile.workWeight, null, "No work sessions logged yet", true)
        } else {
            val avgMins = workSessions.take(14).map { it.durationMinutes.toDouble() }.average()
            val target = max(60.0, profile.dailyWorkTargetMinutes.toDouble())
            val ratio = min(1.0, avgMins / target)
            val pct = (ratio * 100.0).coerceIn(0.0, 100.0)
            CategoryScore(
                "Work & Time Management",
                profile.workWeight,
                pct,
                "Avg ${formatHoursMinutes(avgMins.roundToInt())} / target ${formatHoursMinutes(profile.dailyWorkTargetMinutes)}",
                false
            )
        }

        // 6. Sleep consistency
        val sleepScore: CategoryScore = if (sleepRecords.isEmpty()) {
            CategoryScore("Sleep Consistency", profile.sleepWeight, null, "No sleep logs recorded yet", true)
        } else {
            val target = max(180.0, profile.dailySleepTargetMinutes.toDouble())
            val avgDur = sleepRecords.take(14).map { it.durationMinutes.toDouble() }.average()
            val avgQual = sleepRecords.take(14).map { it.qualityRating.toDouble() }.average()
            val durScore = max(0.0, 100.0 - (abs(avgDur - target) / target) * 100.0)
            val qualScore = (avgQual / 5.0) * 100.0
            val combined = (durScore * 0.65 + qualScore * 0.35).coerceIn(0.0, 100.0)
            CategoryScore(
                "Sleep Consistency",
                profile.sleepWeight,
                combined,
                "Avg ${formatHoursMinutes(avgDur.roundToInt())} · Quality ${String.format(Locale.UK, "%.1f", avgQual)}/5",
                false
            )
        }

        // 7. Life goals & milestones
        val goalScore: CategoryScore = if (lifeGoals.isEmpty()) {
            CategoryScore("Life Goals & Milestones", profile.goalsWeight, null, "No life goals added yet", true)
        } else {
            val avgProgress = lifeGoals.map { it.progressPercent.toDouble() }.average()
            val completedCount = lifeGoals.count { it.status == "COMPLETED" }
            CategoryScore(
                "Life Goals & Milestones",
                profile.goalsWeight,
                avgProgress,
                "${lifeGoals.size} goals · $completedCount completed",
                false
            )
        }

        val all = listOf(careerScore, eduScore, prodScore, finScore, workScore, sleepScore, goalScore)
        val active = all.filter { !it.insufficientData && it.score != null && it.weight > 0 }
        val activeWeight = active.sumOf { it.weight }
        val overall = if (activeWeight > 0) {
            val weighted = active.sumOf { (it.score ?: 0.0) * it.weight } / activeWeight.toDouble()
            weighted.roundToInt().coerceIn(0, 100)
        } else null

        return PerformanceReport(
            overallScore = overall,
            activeWeightTotal = activeWeight,
            categories = all,
            strongestCategory = active.maxByOrNull { it.score ?: 0.0 },
            improvementCategory = active.minByOrNull { it.score ?: 100.0 }
        )
    }

    fun calculateVisaCountdown(visa: VisaRecord?): VisaCountdown? {
        if (visa == null || visa.expiryDateMs <= 0L) return null
        val now = System.currentTimeMillis()
        val daysRem = (visa.expiryDateMs - now) / 86_400_000L
        val months = max(0L, daysRem / 30L)
        val extraDays = max(0L, daysRem % 30L)
        val passportDays = if (visa.passportExpiryMs > 0L) (visa.passportExpiryMs - now) / 86_400_000L else null
        val milestones = visa.alertDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.sortedDescending()
        val nextMilestone = milestones.firstOrNull { it <= daysRem } ?: milestones.lastOrNull()
        val urgency = when {
            daysRem <= 30 -> "CRITICAL"
            daysRem <= 90 -> "WARNING"
            daysRem <= 180 -> "PLANNING"
            else -> "ON_TRACK"
        }
        return VisaCountdown(
            visaType = visa.visaType,
            daysRemaining = daysRem,
            monthsRemaining = months,
            extraDays = extraDays,
            passportDaysRemaining = passportDays,
            nextAlertMilestone = nextMilestone,
            urgencyLevel = urgency
        )
    }

    fun computeTodaysPriorities(
        tasks: List<TaskItem>,
        jobs: List<JobApplication>,
        visa: VisaCountdown?,
        lifeGoals: List<LifeGoal>
    ): List<PriorityItem> {
        val now = System.currentTimeMillis()
        val list = mutableListOf<PriorityItem>()

        if (visa != null && visa.daysRemaining <= 180) {
            list += PriorityItem(
                title = "UK Visa expires in ${visa.daysRemaining} days",
                subtitle = "${visa.visaType} · Review sponsorship & immigration deadlines",
                urgency = if (visa.daysRemaining <= 60) "CRITICAL" else "HIGH",
                module = LifeModule.UK_VISA_TRACKER
            )
        }

        tasks.filter { it.status != "DONE" && it.dueDateMs > 0L && it.dueDateMs < now }
            .take(2)
            .forEach { task ->
                list += PriorityItem(
                    title = "Overdue: ${task.title}",
                    subtitle = "${task.category} · Due ${formatDate(task.dueDateMs)}",
                    urgency = "CRITICAL",
                    module = LifeModule.DAILY_TASKS
                )
            }

        jobs.filter { it.stage in listOf("INTERVIEW_SCHEDULED", "SECOND_INTERVIEW", "ASSESSMENT") }
            .take(2)
            .forEach { app ->
                list += PriorityItem(
                    title = "${app.stage.replace("_", " ")}: ${app.jobTitle}",
                    subtitle = "${app.company} · ${app.location}",
                    urgency = "HIGH",
                    module = LifeModule.JOB_APPLICATIONS
                )
            }

        tasks.filter { it.status != "DONE" && (it.priority == "URGENT" || it.priority == "HIGH") }
            .filter { it.dueDateMs == 0L || it.dueDateMs >= now }
            .take(2)
            .forEach { task ->
                list += PriorityItem(
                    title = task.title,
                    subtitle = "${task.priority} priority · ${task.category}",
                    urgency = "HIGH",
                    module = LifeModule.DAILY_TASKS
                )
            }

        lifeGoals.filter { it.status == "DELAYED" || (it.status == "ACTIVE" && it.progressPercent < 25) }
            .take(1)
            .forEach { goal ->
                list += PriorityItem(
                    title = "Attention needed: ${goal.title}",
                    subtitle = "${goal.level.replace("_", " ")} · ${goal.progressPercent}% progress",
                    urgency = "NORMAL",
                    module = LifeModule.LIFE_GOALS
                )
            }

        return list.take(5)
    }

    fun projectFinancialIndependence(
        currentWealth: Double,
        monthlyContribution: Double,
        annualReturnPercent: Double,
        years: Int
    ): List<Pair<Int, Double>> {
        val monthlyRate = (annualReturnPercent / 100.0) / 12.0
        var balance = currentWealth
        val points = mutableListOf(0 to balance)
        for (year in 1..years.coerceIn(1, 40)) {
            repeat(12) {
                balance = balance * (1.0 + monthlyRate) + monthlyContribution
            }
            points += year to balance
        }
        return points
    }

    fun buildLiveAiContext(
        profile: UserProfile,
        perf: PerformanceReport,
        finance: FinancialSummary,
        visa: VisaCountdown?,
        tasks: List<TaskItem>,
        workSessions: List<WorkSession>,
        sleepRecords: List<SleepRecord>,
        careerGoals: List<CareerGoal>,
        careerSkills: List<CareerSkill>,
        courses: List<CourseItem>,
        lifeGoals: List<LifeGoal>,
        investments: List<InvestmentHolding>,
        jobs: List<JobApplication>,
        shopping: List<ShoppingItem>,
        travels: List<TravelPlan>
    ): String {
        val base = profile.baseCurrency
        val weekCutoff = System.currentTimeMillis() - 7 * 86_400_000L
        val weeklyWorkMins = workSessions.filter { it.startTimeMs >= weekCutoff || it.startTimeMs == 0L }.sumOf { it.durationMinutes }
        val totalStudyHours = courses.sumOf { it.studyHoursLogged }
        val avgSleepMins = if (sleepRecords.isNotEmpty()) sleepRecords.map { it.durationMinutes }.average().roundToInt() else 0
        val cseHoldings = investments.filter { it.exchange == "CSE" }
        val cseInvestedLkr = cseHoldings.sumOf { it.shares * it.averageBuyPrice + it.transactionFees }
        val cseCurrentLkr = cseHoldings.sumOf { it.shares * it.currentPrice }

        return buildString {
            appendLine("User: ${profile.displayName} | Base Currency: $base | Date: ${formatDate(System.currentTimeMillis())}")
            appendLine("Performance Score: ${perf.overallScore?.toString() ?: "Insufficient Data"} / 100 (Active Weight: ${perf.activeWeightTotal}%)")
            perf.categories.forEach {
                appendLine("  - ${it.name} (${it.weight}%): ${if (it.insufficientData) "Insufficient Data" else "${it.score?.roundToInt()}/100 (${it.summary})"}")
            }
            appendLine("Tasks: Total=${tasks.size}, Done=${tasks.count { it.status == "DONE" }}, Pending=${tasks.count { it.status != "DONE" }}, Overdue=${tasks.count { it.status != "DONE" && it.dueDateMs > 0 && it.dueDateMs < System.currentTimeMillis() }}")
            tasks.filter { it.status != "DONE" }.take(8).forEach {
                appendLine("  * [${it.priority}] ${it.title} (${it.category}, status=${it.status})")
            }
            appendLine("Work Hours (recent 7d): ${formatHoursMinutes(weeklyWorkMins)} across ${workSessions.size} sessions")
            appendLine("Sleep: ${sleepRecords.size} logs, avg duration=${formatHoursMinutes(avgSleepMins)}, target=${formatHoursMinutes(profile.dailySleepTargetMinutes)}")
            appendLine("Career Goals: ${careerGoals.size} | Career Readiness: ${calculateCareerReadiness(careerSkills)?.let { "$it%" } ?: "No skills logged"}")
            careerSkills.take(10).forEach {
                appendLine("  * Skill: ${it.name} (${it.targetRole}, ${it.currentProficiency}/${it.targetProficiency}, ${it.status})")
            }
            appendLine("Education: ${courses.size} courses, total study hours=${String.format(Locale.UK, "%.1f", totalStudyHours)}h, certifications=${courses.count { it.certified }}")
            appendLine("Life Goals: ${lifeGoals.size} total, ${lifeGoals.count { it.status == "COMPLETED" }} completed, ${lifeGoals.count { it.status == "DELAYED" }} delayed")
            lifeGoals.take(8).forEach {
                appendLine("  * [${it.level}] ${it.title}: ${it.progressPercent}% (${it.status})")
            }
            appendLine("Finances (30d, $base): Income=${formatMoney(finance.monthlyIncome, base)}, Expense=${formatMoney(finance.monthlyExpense, base)}, SavingsRate=${String.format(Locale.UK, "%.1f", finance.savingsRatePercent)}%, NetWorth=${formatMoney(finance.estimatedNetWorth, base)}")
            appendLine("Investments: ${investments.size} holdings | Portfolio Value=${formatMoney(finance.investmentPortfolioValue, base)} | Unrealised P&L=${formatMoney(finance.investmentUnrealisedPnl, base)} | Dividends=${formatMoney(finance.totalDividends, base)}")
            appendLine("  * CSE Sri Lanka: ${cseHoldings.size} holdings, Invested=LKR ${String.format(Locale.UK, "%,.2f", cseInvestedLkr)}, Current=LKR ${String.format(Locale.UK, "%,.2f", cseCurrentLkr)}")
            appendLine("Job Applications: Total=${jobs.size}, Submitted=${jobs.count { it.stage == "SUBMITTED" }}, Interviews=${jobs.count { it.stage.contains("INTERVIEW") }}, Offers=${jobs.count { it.stage == "OFFER" }}")
            jobs.take(8).forEach {
                appendLine("  * ${it.jobTitle} @ ${it.company} — Stage: ${it.stage}, Follow-up: ${formatDate(it.followUpDateMs)}")
            }
            appendLine("UK Visa: ${visa?.let { "${it.visaType} — ${it.daysRemaining} days remaining (${it.monthsRemaining}m ${it.extraDays}d), urgency=${it.urgencyLevel}" } ?: "Not configured yet"}")
            appendLine("Shopping: ${shopping.count { !it.purchased }} pending items | Travel: ${travels.size} trips planned")
        }
    }

    fun buildCsvExport(
        profile: UserProfile,
        tasks: List<TaskItem>,
        transactions: List<FinanceTransaction>,
        investments: List<InvestmentHolding>,
        jobs: List<JobApplication>
    ): String = buildString {
        appendLine("Section,Title,CategoryOrExchange,StatusOrType,Value,CurrencyOrUnit,Date")
        tasks.forEach {
            appendLine("Task,\"${it.title.replace("\"", "'")}\",${it.category},${it.status},${it.priority},Priority,${formatDate(it.dueDateMs)}")
        }
        transactions.forEach {
            appendLine("Finance,\"${it.title.replace("\"", "'")}\",${it.category},${it.txType},${it.amount},${it.currency},${formatDate(it.dateMs)}")
        }
        investments.forEach {
            appendLine("Investment,\"${it.companyName.replace("\"", "'")} (${it.ticker})\",${it.exchange},${it.priceSource},${it.shares * it.currentPrice},${it.currency},${formatDate(it.priceUpdatedAtMs)}")
        }
        jobs.forEach {
            appendLine("JobApplication,\"${it.jobTitle.replace("\"", "'")} @ ${it.company.replace("\"", "'")}\",${it.category},${it.stage},1,Role,${formatDate(it.applicationDateMs)}")
        }
        appendLine("Profile,\"${profile.displayName.replace("\"", "'")}\",BaseCurrency,ACTIVE,1,${profile.baseCurrency},${formatDate(System.currentTimeMillis())}")
    }
}
