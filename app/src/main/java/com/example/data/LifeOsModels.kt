package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LifeModule(val title: String, val group: String) {
    OVERVIEW("Overview", "Command"),
    MY_PERFORMANCE("My Performance", "Command"),
    LIFE_GOALS("Life Goals", "Command"),
    CAREER_DEVELOPMENT("Career Development", "Career & Study"),
    CAREER_READINESS("Career Readiness", "Career & Study"),
    EDUCATION("Education", "Career & Study"),
    DAILY_TASKS("Daily Tasks", "Productivity"),
    WORK_HOURS("Work Hours", "Productivity"),
    SLEEP_TRACKER("Sleep Tracker", "Productivity"),
    FINANCES("Finances", "Finance & Wealth"),
    FINANCIAL_INDEPENDENCE("Financial Independence", "Finance & Wealth"),
    INVESTMENTS("Investments", "Finance & Wealth"),
    SHOPPING("Shopping", "Lifestyle"),
    TRAVEL("Travel", "Lifestyle"),
    UK_VISA_TRACKER("UK Visa Tracker", "Employment & Visa"),
    JOB_DISCOVERY("Job Discovery", "Employment & Visa"),
    JOB_APPLICATIONS("Job Applications", "Employment & Visa"),
    AI_ASSISTANT("AI Assistant", "Intelligence"),
    REPORTS("Reports", "Intelligence"),
    NOTIFICATIONS("Notifications", "System"),
    SETTINGS("Settings", "System")
}

enum class DashboardTimeframe(val label: String, val daysWindow: Long) {
    DAILY("Daily", 1L),
    WEEKLY("Weekly", 7L),
    MONTHLY("Monthly", 30L),
    QUARTERLY("Quarterly", 90L),
    YEARLY("Yearly", 365L)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "User",
    val email: String = "",
    val baseCurrency: String = "GBP",
    val darkMode: Boolean = true,
    val careerWeight: Int = 20,
    val educationWeight: Int = 20,
    val productivityWeight: Int = 15,
    val financeWeight: Int = 15,
    val workWeight: Int = 10,
    val sleepWeight: Int = 10,
    val goalsWeight: Int = 10,
    val dailyWorkTargetMinutes: Int = 480,
    val dailySleepTargetMinutes: Int = 450,
    val emergencyFundTarget: Double = 6000.0,
    val savingsTarget: Double = 15000.0,
    val investmentTarget: Double = 25000.0,
    val wealthTarget: Double = 250000.0,
    val fiTargetDate: String = "2035-12-31",
    val quietHoursEnabled: Boolean = false,
    val hiddenWidgets: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "PERSONAL",
    val priority: String = "MEDIUM",
    val status: String = "TODO",
    val dueDateMs: Long = 0L,
    val recurrence: String = "NONE",
    val linkedGoalId: String = "",
    val reminderEnabled: Boolean = false,
    val calendarSynced: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Deep Work",
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val durationMinutes: Int = 60,
    val breakMinutes: Int = 0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SleepRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateLabel: String = "",
    val bedtimeMs: Long = 0L,
    val wakeTimeMs: Long = 0L,
    val durationMinutes: Int = 450,
    val qualityRating: Int = 4,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShoppingItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "GROCERIES",
    val priority: String = "MEDIUM",
    val quantity: Int = 1,
    val estimatedPrice: Double = 0.0,
    val actualPrice: Double = 0.0,
    val currency: String = "GBP",
    val purchased: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TravelPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val destination: String = "",
    val departureDateMs: Long = 0L,
    val returnDateMs: Long = 0L,
    val transport: String = "",
    val accommodation: String = "",
    val bookingRef: String = "",
    val budget: Double = 0.0,
    val actualSpent: Double = 0.0,
    val currency: String = "GBP",
    val packingNotes: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareerGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetRole: String = "DevSecOps Engineer",
    val horizon: String = "SHORT",
    val domain: String = "DevSecOps",
    val targetDateMs: Long = 0L,
    val progressPercent: Int = 0,
    val certificationTarget: String = "",
    val projectTarget: String = "",
    val status: String = "ACTIVE",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareerSkill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val targetRole: String = "DevSecOps Engineer",
    val dimension: String = "TECHNICAL",
    val currentProficiency: Int = 40,
    val targetProficiency: Int = 85,
    val status: String = "LEARNING",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CourseItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val provider: String = "",
    val url: String = "",
    val status: String = "IN_PROGRESS",
    val completedLessons: Int = 0,
    val totalLessons: Int = 10,
    val studyHoursLogged: Double = 0.0,
    val weeklyTargetHours: Double = 5.0,
    val deadlineMs: Long = 0L,
    val certificationName: String = "",
    val certified: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LifeGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "CAREER",
    val level: String = "ANNUAL",
    val priority: String = "HIGH",
    val startDateMs: Long = 0L,
    val targetDateMs: Long = 0L,
    val progressPercent: Int = 0,
    val targetOutcome: String = "",
    val successCriteria: String = "",
    val parentGoalId: String = "",
    val status: String = "ACTIVE",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = "EXPENSE",
    val title: String = "",
    val category: String = "General",
    val amount: Double = 0.0,
    val currency: String = "GBP",
    val dateMs: Long = 0L,
    val recurring: Boolean = false,
    val subscription: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NetWorthItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemType: String = "ASSET",
    val name: String = "",
    val category: String = "Savings",
    val amount: Double = 0.0,
    val currency: String = "GBP",
    val recordedDateMs: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InvestmentHolding(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "",
    val stockName: String = "",
    val ticker: String = "",
    val exchange: String = "CSE",
    val purchaseDateMs: Long = 0L,
    val shares: Double = 1.0,
    val averageBuyPrice: Double = 0.0,
    val currentPrice: Double = 0.0,
    val priceSource: String = "MANUAL",
    val transactionFees: Double = 0.0,
    val dividendsReceived: Double = 0.0,
    val realisedPnl: Double = 0.0,
    val currency: String = "LKR",
    val priceUpdatedAtMs: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JobApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val jobTitle: String = "",
    val company: String = "",
    val category: String = "DevSecOps Engineer",
    val location: String = "London, UK",
    val workMode: String = "HYBRID",
    val salaryText: String = "",
    val experienceLevel: String = "Graduate / Junior",
    val jobUrl: String = "",
    val jobDescription: String = "",
    val stage: String = "DISCOVERED",
    val applicationDateMs: Long = 0L,
    val deadlineMs: Long = 0L,
    val interviewDateMs: Long = 0L,
    val followUpDateMs: Long = 0L,
    val cvVersion: String = "v1.0",
    val contactPerson: String = "",
    val verified: Boolean = true,
    val notes: String = "",
    val feedback: String = "",
    val stageHistory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VisaRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val visaType: String = "UK Graduate Route (PSW)",
    val issueDateMs: Long = 0L,
    val expiryDateMs: Long = 0L,
    val passportExpiryMs: Long = 0L,
    val alertDaysCsv: String = "180,120,90,60,30,14,7",
    val customDeadlineTitle: String = "",
    val customDeadlineDateMs: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "Tasks",
    val read: Boolean = false,
    val priority: String = "NORMAL",
    val scheduledForMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ChatMessage(
    val id: String,
    val role: String,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val suggestedTaskTitle: String? = null
)

object LifeOsConstants {
    val TASK_CATEGORIES = listOf("CAREER", "EDUCATION", "WORK", "FINANCE", "PERSONAL", "HEALTH", "SHOPPING", "TRAVEL", "OTHER")
    val TASK_PRIORITIES = listOf("LOW", "MEDIUM", "HIGH", "URGENT")
    val TASK_STATUSES = listOf("TODO", "IN_PROGRESS", "DONE")
    val TASK_RECURRENCES = listOf("NONE", "DAILY", "WEEKLY", "MONTHLY")

    val SHOPPING_CATEGORIES = listOf("GROCERIES", "ELECTRONICS", "CLOTHING", "HOUSEHOLD", "PERSONAL", "TECHNOLOGY", "OTHER")
    val CAREER_DOMAINS = listOf("Artificial Intelligence", "DevOps", "DevSecOps", "Cloud Computing", "Cybersecurity", "Machine Learning")
    val SKILL_DIMENSIONS = listOf("TECHNICAL", "LANGUAGE", "TOOL", "CLOUD", "CERTIFICATION", "EXPERIENCE", "PROJECT", "COMMUNICATION")
    val LIFE_GOAL_CATEGORIES = listOf("CAREER", "EDUCATION", "FINANCIAL", "INVESTMENT", "PERSONAL", "HEALTH", "TRAVEL", "LIFESTYLE", "OTHER")
    val LIFE_GOAL_LEVELS = listOf("LONG_TERM", "ANNUAL", "QUARTERLY", "MONTHLY", "WEEKLY")
    val CURRENCIES = listOf("GBP", "USD", "LKR")
    val EXCHANGES = listOf("CSE", "US", "UK")
    val JOB_CATEGORIES = listOf(
        "AI Engineer", "Artificial Intelligence Developer", "Machine Learning Engineer",
        "AI Research Engineer", "DevOps Engineer", "Junior DevOps Engineer",
        "DevSecOps Engineer", "Cloud Engineer", "Cloud Security Engineer",
        "Cybersecurity Engineer", "Graduate Technology"
    )
    val JOB_STAGES = listOf(
        "DISCOVERED", "SHORTLISTED", "UNDER_REVIEW", "CV_PREPARED",
        "SUBMITTED", "ASSESSMENT", "INTERVIEW_SCHEDULED", "INTERVIEW_COMPLETED",
        "SECOND_INTERVIEW", "OFFER", "REJECTED", "WITHDRAWN"
    )
    val WORK_MODES = listOf("REMOTE", "HYBRID", "ONSITE")
    val NOTIFICATION_CATEGORIES = listOf(
        "Career", "Education", "Tasks", "Work", "Finance", "Investments",
        "Sleep", "Shopping", "Travel", "Job Applications", "Visa", "Life Goals"
    )
}
