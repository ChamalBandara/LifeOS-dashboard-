package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LifeOsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUid(expectedUid: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUid) { "Authenticated user mismatch; aborting operation." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        uid: String,
        collectionName: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        requireUid(uid)
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        requireUid(uid)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTasks(uid: String) = observeSubcollection(uid, "tasks", TaskItem::class.java)
    fun observeWorkSessions(uid: String) = observeSubcollection(uid, "workSessions", WorkSession::class.java)
    fun observeSleepRecords(uid: String) = observeSubcollection(uid, "sleepRecords", SleepRecord::class.java)
    fun observeShoppingItems(uid: String) = observeSubcollection(uid, "shoppingItems", ShoppingItem::class.java)
    fun observeTravelPlans(uid: String) = observeSubcollection(uid, "travelPlans", TravelPlan::class.java)
    fun observeCareerGoals(uid: String) = observeSubcollection(uid, "careerGoals", CareerGoal::class.java)
    fun observeCareerSkills(uid: String) = observeSubcollection(uid, "careerSkills", CareerSkill::class.java)
    fun observeCourses(uid: String) = observeSubcollection(uid, "courses", CourseItem::class.java)
    fun observeLifeGoals(uid: String) = observeSubcollection(uid, "lifeGoals", LifeGoal::class.java)
    fun observeTransactions(uid: String) = observeSubcollection(uid, "transactions", FinanceTransaction::class.java)
    fun observeNetWorthItems(uid: String) = observeSubcollection(uid, "netWorthItems", NetWorthItem::class.java)
    fun observeInvestments(uid: String) = observeSubcollection(uid, "investments", InvestmentHolding::class.java)
    fun observeJobApplications(uid: String) = observeSubcollection(uid, "jobApplications", JobApplication::class.java)
    fun observeVisaRecords(uid: String) = observeSubcollection(uid, "visaRecords", VisaRecord::class.java)
    fun observeNotifications(uid: String) = observeSubcollection(uid, "notifications", AppNotification::class.java)

    suspend fun ensureUserProfile(uid: String, displayName: String, email: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUid(uid)
            val snap = userDoc(uid).get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "LifeOS User" }.take(100)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.trim().take(200),
                    "baseCurrency" to "GBP",
                    "darkMode" to true,
                    "careerWeight" to 20,
                    "educationWeight" to 20,
                    "productivityWeight" to 15,
                    "financeWeight" to 15,
                    "workWeight" to 10,
                    "sleepWeight" to 10,
                    "goalsWeight" to 10,
                    "dailyWorkTargetMinutes" to 480,
                    "dailySleepTargetMinutes" to 450,
                    "emergencyFundTarget" to 6000.0,
                    "savingsTarget" to 15000.0,
                    "investmentTarget" to 25000.0,
                    "wealthTarget" to 250000.0,
                    "fiTargetDate" to "2035-12-31",
                    "quietHoursEnabled" to false,
                    "hiddenWidgets" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc(uid).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(uid: String, updates: Map<String, Any>): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUid(uid)
            val finalMap = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).update(finalMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun createDoc(
        uid: String,
        collection: String,
        fields: Map<String, Any?>,
        docId: String? = null
    ): Result<Unit> {
        var path = "users/$uid/$collection"
        return try {
            requireUid(uid)
            val ref = if (docId.isNullOrBlank()) {
                userDoc(uid).collection(collection).document()
            } else {
                userDoc(uid).collection(collection).document(docId)
            }
            path = ref.path
            val cleaned = mutableMapOf<String, Any>().apply {
                fields.forEach { (key, value) -> if (value != null) put(key, value) }
                put("userId", uid)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(cleaned).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun updateDoc(
        uid: String,
        collection: String,
        docId: String,
        fields: Map<String, Any?>
    ): Result<Unit> {
        val path = "users/$uid/$collection/$docId"
        return try {
            requireUid(uid)
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val cleaned = mutableMapOf<String, Any>().apply {
                fields.forEach { (key, value) -> if (value != null) put(key, value) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).collection(collection).document(docId).update(cleaned).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDoc(uid: String, collection: String, docId: String): Result<Unit> {
        val path = "users/$uid/$collection/$docId"
        return try {
            requireUid(uid)
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            userDoc(uid).collection(collection).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TASKS ---
    suspend fun addTask(uid: String, item: TaskItem): Result<Unit> = createDoc(
        uid, "tasks",
        mapOf(
            "title" to item.title.trim().take(160),
            "description" to item.description.trim().take(1000),
            "category" to item.category,
            "priority" to item.priority,
            "status" to item.status,
            "dueDateMs" to item.dueDateMs,
            "recurrence" to item.recurrence,
            "linkedGoalId" to item.linkedGoalId.take(128),
            "reminderEnabled" to item.reminderEnabled,
            "calendarSynced" to item.calendarSynced
        )
    )

    suspend fun updateTaskStatus(uid: String, taskId: String, status: String): Result<Unit> =
        updateDoc(uid, "tasks", taskId, mapOf("status" to status))

    suspend fun markTaskCalendarSynced(uid: String, taskId: String): Result<Unit> =
        updateDoc(uid, "tasks", taskId, mapOf("calendarSynced" to true))

    // --- WORK SESSIONS ---
    suspend fun addWorkSession(uid: String, item: WorkSession): Result<Unit> = createDoc(
        uid, "workSessions",
        mapOf(
            "title" to item.title.trim().take(160),
            "category" to item.category.trim().ifBlank { "Deep Work" }.take(64),
            "startTimeMs" to item.startTimeMs,
            "endTimeMs" to item.endTimeMs,
            "durationMinutes" to item.durationMinutes.coerceIn(1, 1440),
            "breakMinutes" to item.breakMinutes.coerceIn(0, 720),
            "notes" to item.notes.trim().take(1000)
        )
    )

    // --- SLEEP RECORDS ---
    suspend fun addSleepRecord(uid: String, item: SleepRecord): Result<Unit> = createDoc(
        uid, "sleepRecords",
        mapOf(
            "dateLabel" to item.dateLabel.trim().take(32),
            "bedtimeMs" to item.bedtimeMs,
            "wakeTimeMs" to item.wakeTimeMs,
            "durationMinutes" to item.durationMinutes.coerceIn(30, 1440),
            "qualityRating" to item.qualityRating.coerceIn(1, 5),
            "notes" to item.notes.trim().take(1000)
        )
    )

    // --- SHOPPING ---
    suspend fun addShoppingItem(uid: String, item: ShoppingItem): Result<Unit> = createDoc(
        uid, "shoppingItems",
        mapOf(
            "name" to item.name.trim().take(140),
            "description" to item.description.trim().take(500),
            "category" to item.category,
            "priority" to item.priority,
            "quantity" to item.quantity.coerceIn(1, 9999),
            "estimatedPrice" to item.estimatedPrice.coerceAtLeast(0.0),
            "actualPrice" to item.actualPrice.coerceAtLeast(0.0),
            "currency" to item.currency,
            "purchased" to item.purchased
        )
    )

    suspend fun toggleShoppingPurchased(uid: String, itemId: String, purchased: Boolean, actualPrice: Double): Result<Unit> =
        updateDoc(uid, "shoppingItems", itemId, mapOf("purchased" to purchased, "actualPrice" to actualPrice.coerceAtLeast(0.0)))

    // --- TRAVEL ---
    suspend fun addTravelPlan(uid: String, item: TravelPlan): Result<Unit> = createDoc(
        uid, "travelPlans",
        mapOf(
            "destination" to item.destination.trim().take(140),
            "departureDateMs" to item.departureDateMs,
            "returnDateMs" to item.returnDateMs,
            "transport" to item.transport.trim().take(200),
            "accommodation" to item.accommodation.trim().take(200),
            "bookingRef" to item.bookingRef.trim().take(120),
            "budget" to item.budget.coerceAtLeast(0.0),
            "actualSpent" to item.actualSpent.coerceAtLeast(0.0),
            "currency" to item.currency,
            "packingNotes" to item.packingNotes.trim().take(1500),
            "notes" to item.notes.trim().take(1500)
        )
    )

    // --- CAREER GOALS & SKILLS ---
    suspend fun addCareerGoal(uid: String, item: CareerGoal): Result<Unit> = createDoc(
        uid, "careerGoals",
        mapOf(
            "title" to item.title.trim().take(160),
            "targetRole" to item.targetRole.trim().take(120),
            "horizon" to item.horizon,
            "domain" to item.domain.trim().take(80),
            "targetDateMs" to item.targetDateMs,
            "progressPercent" to item.progressPercent.coerceIn(0, 100),
            "certificationTarget" to item.certificationTarget.trim().take(200),
            "projectTarget" to item.projectTarget.trim().take(200),
            "status" to item.status,
            "notes" to item.notes.trim().take(1500)
        )
    )

    suspend fun updateCareerGoalProgress(uid: String, goalId: String, progress: Int, status: String): Result<Unit> =
        updateDoc(uid, "careerGoals", goalId, mapOf("progressPercent" to progress.coerceIn(0, 100), "status" to status))

    suspend fun addCareerSkill(uid: String, item: CareerSkill): Result<Unit> = createDoc(
        uid, "careerSkills",
        mapOf(
            "name" to item.name.trim().take(120),
            "targetRole" to item.targetRole.trim().take(120),
            "dimension" to item.dimension,
            "currentProficiency" to item.currentProficiency.coerceIn(0, 100),
            "targetProficiency" to item.targetProficiency.coerceIn(0, 100),
            "status" to item.status,
            "notes" to item.notes.trim().take(1000)
        )
    )

    suspend fun updateCareerSkill(uid: String, skillId: String, proficiency: Int, status: String): Result<Unit> =
        updateDoc(uid, "careerSkills", skillId, mapOf("currentProficiency" to proficiency.coerceIn(0, 100), "status" to status))

    // --- COURSES ---
    suspend fun addCourse(uid: String, item: CourseItem): Result<Unit> = createDoc(
        uid, "courses",
        mapOf(
            "title" to item.title.trim().take(160),
            "provider" to item.provider.trim().take(120),
            "url" to item.url.trim().take(500),
            "status" to item.status,
            "completedLessons" to item.completedLessons.coerceAtLeast(0),
            "totalLessons" to item.totalLessons.coerceAtLeast(1),
            "studyHoursLogged" to item.studyHoursLogged.coerceAtLeast(0.0),
            "weeklyTargetHours" to item.weeklyTargetHours.coerceIn(0.0, 168.0),
            "deadlineMs" to item.deadlineMs,
            "certificationName" to item.certificationName.trim().take(160),
            "certified" to item.certified,
            "notes" to item.notes.trim().take(1500)
        )
    )

    suspend fun updateCourseProgress(
        uid: String,
        courseId: String,
        completedLessons: Int,
        studyHoursLogged: Double,
        status: String,
        certified: Boolean
    ): Result<Unit> = updateDoc(
        uid, "courses", courseId,
        mapOf(
            "completedLessons" to completedLessons.coerceAtLeast(0),
            "studyHoursLogged" to studyHoursLogged.coerceAtLeast(0.0),
            "status" to status,
            "certified" to certified
        )
    )

    // --- LIFE GOALS ---
    suspend fun addLifeGoal(uid: String, item: LifeGoal): Result<Unit> = createDoc(
        uid, "lifeGoals",
        mapOf(
            "title" to item.title.trim().take(160),
            "description" to item.description.trim().take(1500),
            "category" to item.category,
            "level" to item.level,
            "priority" to item.priority,
            "startDateMs" to item.startDateMs,
            "targetDateMs" to item.targetDateMs,
            "progressPercent" to item.progressPercent.coerceIn(0, 100),
            "targetOutcome" to item.targetOutcome.trim().take(500),
            "successCriteria" to item.successCriteria.trim().take(500),
            "parentGoalId" to item.parentGoalId.take(128),
            "status" to item.status,
            "notes" to item.notes.trim().take(1500)
        )
    )

    suspend fun updateLifeGoalProgress(uid: String, goalId: String, progress: Int, status: String): Result<Unit> =
        updateDoc(uid, "lifeGoals", goalId, mapOf("progressPercent" to progress.coerceIn(0, 100), "status" to status))

    // --- FINANCE TRANSACTIONS ---
    suspend fun addTransaction(uid: String, item: FinanceTransaction): Result<Unit> = createDoc(
        uid, "transactions",
        mapOf(
            "txType" to item.txType,
            "title" to item.title.trim().take(160),
            "category" to item.category.trim().ifBlank { "General" }.take(64),
            "amount" to item.amount.coerceAtLeast(0.0),
            "currency" to item.currency,
            "dateMs" to item.dateMs,
            "recurring" to item.recurring,
            "subscription" to item.subscription,
            "notes" to item.notes.trim().take(1000)
        )
    )

    // --- NET WORTH / FI ---
    suspend fun addNetWorthItem(uid: String, item: NetWorthItem): Result<Unit> = createDoc(
        uid, "netWorthItems",
        mapOf(
            "itemType" to item.itemType,
            "name" to item.name.trim().take(140),
            "category" to item.category.trim().take(64),
            "amount" to item.amount,
            "currency" to item.currency,
            "recordedDateMs" to item.recordedDateMs,
            "notes" to item.notes.trim().take(1000)
        )
    )

    // --- INVESTMENTS ---
    suspend fun addInvestment(uid: String, item: InvestmentHolding): Result<Unit> = createDoc(
        uid, "investments",
        mapOf(
            "companyName" to item.companyName.trim().take(140),
            "stockName" to item.stockName.trim().take(140),
            "ticker" to item.ticker.trim().uppercase().take(24),
            "exchange" to item.exchange,
            "purchaseDateMs" to item.purchaseDateMs,
            "shares" to item.shares.coerceAtLeast(0.0001),
            "averageBuyPrice" to item.averageBuyPrice.coerceAtLeast(0.0),
            "currentPrice" to item.currentPrice.coerceAtLeast(0.0),
            "priceSource" to item.priceSource,
            "transactionFees" to item.transactionFees.coerceAtLeast(0.0),
            "dividendsReceived" to item.dividendsReceived.coerceAtLeast(0.0),
            "realisedPnl" to item.realisedPnl,
            "currency" to item.currency,
            "priceUpdatedAtMs" to item.priceUpdatedAtMs,
            "notes" to item.notes.trim().take(1000)
        )
    )

    suspend fun updateInvestmentPrice(
        uid: String,
        invId: String,
        currentPrice: Double,
        priceSource: String,
        dividendsReceived: Double
    ): Result<Unit> = updateDoc(
        uid, "investments", invId,
        mapOf(
            "currentPrice" to currentPrice.coerceAtLeast(0.0),
            "priceSource" to priceSource,
            "dividendsReceived" to dividendsReceived.coerceAtLeast(0.0),
            "priceUpdatedAtMs" to System.currentTimeMillis()
        )
    )

    // --- JOB APPLICATIONS ---
    suspend fun addJobApplication(uid: String, item: JobApplication): Result<Unit> = createDoc(
        uid, "jobApplications",
        mapOf(
            "jobTitle" to item.jobTitle.trim().take(160),
            "company" to item.company.trim().take(140),
            "category" to item.category.trim().take(80),
            "location" to item.location.trim().take(120),
            "workMode" to item.workMode,
            "salaryText" to item.salaryText.trim().take(80),
            "experienceLevel" to item.experienceLevel.trim().take(64),
            "jobUrl" to item.jobUrl.trim().take(500),
            "jobDescription" to item.jobDescription.trim().take(3000),
            "stage" to item.stage,
            "applicationDateMs" to item.applicationDateMs,
            "deadlineMs" to item.deadlineMs,
            "interviewDateMs" to item.interviewDateMs,
            "followUpDateMs" to item.followUpDateMs,
            "cvVersion" to item.cvVersion.trim().take(80),
            "contactPerson" to item.contactPerson.trim().take(120),
            "verified" to item.verified,
            "notes" to item.notes.trim().take(1500),
            "feedback" to item.feedback.trim().take(1500),
            "stageHistory" to item.stageHistory.trim().take(3000)
        )
    )

    suspend fun updateJobStage(uid: String, appId: String, newStage: String, updatedHistory: String): Result<Unit> =
        updateDoc(uid, "jobApplications", appId, mapOf("stage" to newStage, "stageHistory" to updatedHistory.take(3000)))

    // --- UK VISA ---
    suspend fun saveVisaRecord(uid: String, item: VisaRecord): Result<Unit> {
        val docId = item.id.ifBlank { "uk_psw_primary" }
        val existingSnap = try {
            userDoc(uid).collection("visaRecords").document(docId).get().await()
        } catch (_: Exception) { null }

        return if (existingSnap != null && existingSnap.exists()) {
            updateDoc(
                uid, "visaRecords", docId,
                mapOf(
                    "visaType" to item.visaType.trim().take(120),
                    "issueDateMs" to item.issueDateMs,
                    "expiryDateMs" to item.expiryDateMs,
                    "passportExpiryMs" to item.passportExpiryMs,
                    "alertDaysCsv" to item.alertDaysCsv.trim().take(120),
                    "customDeadlineTitle" to item.customDeadlineTitle.trim().take(160),
                    "customDeadlineDateMs" to item.customDeadlineDateMs,
                    "notes" to item.notes.trim().take(1500)
                )
            )
        } else {
            createDoc(
                uid, "visaRecords",
                mapOf(
                    "visaType" to item.visaType.trim().take(120),
                    "issueDateMs" to item.issueDateMs,
                    "expiryDateMs" to item.expiryDateMs,
                    "passportExpiryMs" to item.passportExpiryMs,
                    "alertDaysCsv" to item.alertDaysCsv.trim().take(120),
                    "customDeadlineTitle" to item.customDeadlineTitle.trim().take(160),
                    "customDeadlineDateMs" to item.customDeadlineDateMs,
                    "notes" to item.notes.trim().take(1500)
                ),
                docId = docId
            )
        }
    }

    // --- NOTIFICATIONS ---
    suspend fun addNotification(uid: String, item: AppNotification): Result<Unit> = createDoc(
        uid, "notifications",
        mapOf(
            "title" to item.title.trim().take(160),
            "body" to item.body.trim().take(600),
            "category" to item.category.trim().take(48),
            "read" to item.read,
            "priority" to item.priority,
            "scheduledForMs" to item.scheduledForMs
        )
    )

    suspend fun markNotificationRead(uid: String, notifId: String, read: Boolean): Result<Unit> =
        updateDoc(uid, "notifications", notifId, mapOf("read" to read))
}
