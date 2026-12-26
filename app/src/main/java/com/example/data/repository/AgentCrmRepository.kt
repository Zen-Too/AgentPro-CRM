package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AgentProfile
import com.example.data.model.AuditEvent
import com.example.data.model.Customer
import com.example.data.model.Policy
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.ReminderType
import com.example.data.model.ScannedDocument
import com.example.data.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import org.json.JSONArray
import org.json.JSONObject

class AgentCrmRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing records.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Active agent session changed; refusing cross-user access." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun customersCol(uid: String) = userDoc(uid).collection("customers")
    private fun policiesCol(uid: String) = userDoc(uid).collection("policies")
    private fun documentsCol(uid: String) = userDoc(uid).collection("documents")
    private fun remindersCol(uid: String) = userDoc(uid).collection("reminders")
    private fun auditCol(uid: String) = userDoc(uid).collection("audit_events")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Real-time Streams ---

    fun observeProfile(uid: String): Flow<AgentProfile?> = flow {
        requireUserId(uid)
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AgentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, "users/$uid")
        )
    }

    fun observeCustomers(uid: String): Flow<List<Customer>> = flow {
        requireUserId(uid)
        emitAll(
            customersCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/customers")
        )
    }

    fun observePolicies(uid: String): Flow<List<Policy>> = flow {
        requireUserId(uid)
        emitAll(
            policiesCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(Policy::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.nextDueDate.ifBlank { "9999-12-31" } }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/policies")
        )
    }

    fun observeDocuments(uid: String): Flow<List<ScannedDocument>> = flow {
        requireUserId(uid)
        emitAll(
            documentsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(ScannedDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/documents")
        )
    }

    fun observeReminders(uid: String): Flow<List<Reminder>> = flow {
        requireUserId(uid)
        emitAll(
            remindersCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(Reminder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.postponedUntil.ifBlank { it.dueDate } }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/reminders")
        )
    }

    fun observeAuditEvents(uid: String): Flow<List<AuditEvent>> = flow {
        requireUserId(uid)
        emitAll(
            auditCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(AuditEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(100)
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/audit_events")
        )
    }

    // --- Agent Profile ---

    suspend fun ensureAgentProfile(uid: String, displayName: String, email: String): Result<Unit> {
        val path = "users/$uid"
        return runWrite(uid, OperationType.CREATE, path) {
            val doc = userDoc(uid).get().await()
            if (!doc.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.ifBlank { "Insurance Advisor" }.take(100),
                    "email" to email.take(160),
                    "mobile" to "",
                    "agentCode" to "",
                    "branchName" to "",
                    "leadDaysCsv" to "15,7,3,0",
                    "overdueFollowUpEnabled" to true,
                    "notificationsEnabled" to true,
                    "privacyConsentAccepted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userDoc(uid).set(payload).await()
                logAudit(uid, "PROFILE_CREATED", "AGENT", uid, "Initialized agent profile")
            }
        }
    }

    suspend fun updateAgentProfile(uid: String, profile: AgentProfile): Result<Unit> {
        val path = "users/$uid"
        return runWrite(uid, OperationType.UPDATE, path) {
            val cleanName = profile.displayName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Agent name is required." }
            val payload = mapOf(
                "displayName" to cleanName,
                "email" to profile.email.trim().take(160),
                "mobile" to profile.mobile.trim().take(20),
                "agentCode" to profile.agentCode.trim().take(40),
                "branchName" to profile.branchName.trim().take(120),
                "leadDaysCsv" to profile.leadDaysCsv.trim().ifBlank { "15,7,3,0" }.take(40),
                "overdueFollowUpEnabled" to profile.overdueFollowUpEnabled,
                "notificationsEnabled" to profile.notificationsEnabled,
                "privacyConsentAccepted" to profile.privacyConsentAccepted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).update(payload).await()
            logAudit(uid, "PROFILE_UPDATED", "AGENT", uid, "Updated profile and reminder preferences")
        }
    }

    // --- Customers ---

    suspend fun saveCustomer(uid: String, customer: Customer): Result<String> {
        val isNew = customer.id.isBlank()
        val ref = if (isNew) customersCol(uid).document() else customersCol(uid).document(customer.id)
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            requireUserId(uid)
            val name = customer.fullName.trim().take(120)
            require(name.isNotEmpty()) { "Customer name is required." }
            if (customer.dob.isNotBlank()) {
                require(Formatters.isValidIsoDate(customer.dob.trim())) {
                    "Date of birth must be YYYY-MM-DD."
                }
            }
            if (customer.anniversaryDate.isNotBlank()) {
                require(Formatters.isValidIsoDate(customer.anniversaryDate.trim())) {
                    "Anniversary date must be YYYY-MM-DD."
                }
            }
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to name,
                    "dob" to customer.dob.trim().take(20),
                    "anniversaryDate" to customer.anniversaryDate.trim().take(20),
                    "mobile" to customer.mobile.trim().take(20),
                    "email" to customer.email.trim().take(160),
                    "address" to customer.address.trim().take(400),
                    "notes" to customer.notes.trim().take(1000),
                    "consentCaptured" to customer.consentCaptured,
                    "consentNotes" to customer.consentNotes.trim().take(300),
                    "whatsappOptIn" to customer.whatsappOptIn,
                    "smsOptIn" to customer.smsOptIn,
                    "optedOutAll" to customer.optedOutAll,
                    "preferredContactMode" to customer.preferredContactMode,
                    "archived" to customer.archived,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
                logAudit(uid, "CUSTOMER_CREATED", "CUSTOMER", ref.id, "Added client: $name")
            } else {
                val payload = mapOf(
                    "fullName" to name,
                    "dob" to customer.dob.trim().take(20),
                    "anniversaryDate" to customer.anniversaryDate.trim().take(20),
                    "mobile" to customer.mobile.trim().take(20),
                    "email" to customer.email.trim().take(160),
                    "address" to customer.address.trim().take(400),
                    "notes" to customer.notes.trim().take(1000),
                    "consentCaptured" to customer.consentCaptured,
                    "consentNotes" to customer.consentNotes.trim().take(300),
                    "whatsappOptIn" to customer.whatsappOptIn,
                    "smsOptIn" to customer.smsOptIn,
                    "optedOutAll" to customer.optedOutAll,
                    "preferredContactMode" to customer.preferredContactMode,
                    "archived" to customer.archived,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(payload).await()
                logAudit(uid, "CUSTOMER_UPDATED", "CUSTOMER", ref.id, "Updated client: $name")
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, ref.path)
            Result.failure(e)
        }
    }

    suspend fun setCustomerArchived(uid: String, customer: Customer, archived: Boolean): Result<Unit> {
        val path = "users/$uid/customers/${customer.id}"
        return runWrite(uid, OperationType.UPDATE, path) {
            customersCol(uid).document(customer.id).update(
                mapOf("archived" to archived, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            logAudit(
                uid,
                if (archived) "CUSTOMER_ARCHIVED" else "CUSTOMER_RESTORED",
                "CUSTOMER",
                customer.id,
                "${if (archived) "Archived" else "Restored"} client: ${customer.fullName}"
            )
        }
    }

    // --- Policies ---

    suspend fun savePolicy(
        uid: String,
        policy: Policy,
        autoCreateReminders: Boolean = false,
        leadDays: List<Int> = listOf(15, 7, 3, 0),
        overdueFollowUpEnabled: Boolean = true,
    ): Result<String> {
        val isNew = policy.id.isBlank()
        val ref = if (isNew) policiesCol(uid).document() else policiesCol(uid).document(policy.id)
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            requireUserId(uid)
            val policyNo = policy.policyNumber.trim().take(40)
            val planName = policy.planName.trim().take(120)
            require(policy.customerId.isNotBlank()) { "Please link this policy to a customer." }
            require(policyNo.isNotEmpty()) { "Policy number is required." }
            require(planName.isNotEmpty()) { "Plan name is required." }
            require(policy.sumAssured in 0L..10_000_000_000L) { "Invalid sum assured value." }
            require(policy.premiumAmount in 0L..1_000_000_000L) { "Invalid premium amount." }
            require(policy.policyTermYears in 0L..120L) { "Policy term must be 0–120 years." }
            require(policy.premiumPayingTermYears in 0L..120L) { "PPT must be 0–120 years." }
            if (policy.commencementDate.isNotBlank()) {
                require(Formatters.isValidIsoDate(policy.commencementDate.trim())) {
                    "Commencement date must be YYYY-MM-DD."
                }
            }
            if (policy.nextDueDate.isNotBlank()) {
                require(Formatters.isValidIsoDate(policy.nextDueDate.trim())) {
                    "Next due date must be YYYY-MM-DD."
                }
            }
            if (policy.maturityDate.isNotBlank()) {
                require(Formatters.isValidIsoDate(policy.maturityDate.trim())) {
                    "Maturity date must be YYYY-MM-DD."
                }
            }

            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "customerId" to policy.customerId.trim(),
                    "customerNameSnapshot" to policy.customerNameSnapshot.trim().take(120).ifBlank { "Client" },
                    "policyNumber" to policyNo,
                    "planName" to planName,
                    "planNumber" to policy.planNumber.trim().take(20),
                    "sumAssured" to policy.sumAssured,
                    "premiumAmount" to policy.premiumAmount,
                    "frequency" to policy.frequency,
                    "commencementDate" to policy.commencementDate.trim().take(20),
                    "nextDueDate" to policy.nextDueDate.trim().take(20),
                    "policyTermYears" to policy.policyTermYears,
                    "premiumPayingTermYears" to policy.premiumPayingTermYears,
                    "maturityDate" to policy.maturityDate.trim().take(20),
                    "status" to policy.status,
                    "nomineeName" to policy.nomineeName.trim().take(120),
                    "nomineeRelation" to policy.nomineeRelation.trim().take(60),
                    "unverifiedFieldsCsv" to policy.unverifiedFieldsCsv.trim().take(500),
                    "notes" to policy.notes.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
                logAudit(uid, "POLICY_CREATED", "POLICY", ref.id, "Added policy $policyNo ($planName)")
            } else {
                val payload = mapOf(
                    "customerId" to policy.customerId.trim(),
                    "customerNameSnapshot" to policy.customerNameSnapshot.trim().take(120).ifBlank { "Client" },
                    "policyNumber" to policyNo,
                    "planName" to planName,
                    "planNumber" to policy.planNumber.trim().take(20),
                    "sumAssured" to policy.sumAssured,
                    "premiumAmount" to policy.premiumAmount,
                    "frequency" to policy.frequency,
                    "commencementDate" to policy.commencementDate.trim().take(20),
                    "nextDueDate" to policy.nextDueDate.trim().take(20),
                    "policyTermYears" to policy.policyTermYears,
                    "premiumPayingTermYears" to policy.premiumPayingTermYears,
                    "maturityDate" to policy.maturityDate.trim().take(20),
                    "status" to policy.status,
                    "nomineeName" to policy.nomineeName.trim().take(120),
                    "nomineeRelation" to policy.nomineeRelation.trim().take(60),
                    "unverifiedFieldsCsv" to policy.unverifiedFieldsCsv.trim().take(500),
                    "notes" to policy.notes.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(payload).await()
                logAudit(uid, "POLICY_UPDATED", "POLICY", ref.id, "Updated policy $policyNo")
            }

            if (autoCreateReminders && Formatters.isValidIsoDate(policy.nextDueDate.trim())) {
                generateDueRemindersForPolicy(
                    uid = uid,
                    policy = policy.copy(id = ref.id, policyNumber = policyNo),
                    leadDays = leadDays,
                    overdueFollowUpEnabled = overdueFollowUpEnabled,
                )
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deletePolicy(uid: String, policy: Policy): Result<Unit> {
        val path = "users/$uid/policies/${policy.id}"
        return runWrite(uid, OperationType.DELETE, path) {
            policiesCol(uid).document(policy.id).delete().await()
            logAudit(uid, "POLICY_DELETED", "POLICY", policy.id, "Deleted policy ${policy.policyNumber}")
        }
    }

    // --- Documents ---

    suspend fun saveDocument(uid: String, document: ScannedDocument): Result<String> {
        val isNew = document.id.isBlank()
        val ref = if (isNew) documentsCol(uid).document() else documentsCol(uid).document(document.id)
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            requireUserId(uid)
            val fileName = document.fileName.trim().take(200)
            require(fileName.isNotEmpty()) { "Document filename is required." }
            require(document.localVaultPath.isNotBlank()) { "Document path is missing." }
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "customerId" to document.customerId.trim(),
                    "policyId" to document.policyId.trim(),
                    "docType" to document.docType,
                    "fileName" to fileName,
                    "mimeType" to document.mimeType.trim().take(100),
                    "localVaultPath" to document.localVaultPath.trim().take(500),
                    "sha256Checksum" to document.sha256Checksum.trim().take(64),
                    "ocrStatus" to document.ocrStatus,
                    "ocrSummary" to document.ocrSummary.trim().take(2000),
                    "uncertainFieldsCsv" to document.uncertainFieldsCsv.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
                logAudit(uid, "DOCUMENT_SAVED", "DOCUMENT", ref.id, "Saved document $fileName (${document.ocrStatus})")
            } else {
                val payload = mapOf(
                    "customerId" to document.customerId.trim(),
                    "policyId" to document.policyId.trim(),
                    "docType" to document.docType,
                    "fileName" to fileName,
                    "mimeType" to document.mimeType.trim().take(100),
                    "localVaultPath" to document.localVaultPath.trim().take(500),
                    "sha256Checksum" to document.sha256Checksum.trim().take(64),
                    "ocrStatus" to document.ocrStatus,
                    "ocrSummary" to document.ocrSummary.trim().take(2000),
                    "uncertainFieldsCsv" to document.uncertainFieldsCsv.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(payload).await()
                logAudit(uid, "DOCUMENT_UPDATED", "DOCUMENT", ref.id, "Verified document $fileName")
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, ref.path)
            Result.failure(e)
        }
    }

    // --- Reminders ---

    suspend fun saveReminder(uid: String, reminder: Reminder): Result<String> {
        val isNew = reminder.id.isBlank()
        val ref = if (isNew) remindersCol(uid).document() else remindersCol(uid).document(reminder.id)
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            requireUserId(uid)
            val title = reminder.title.trim().take(160)
            require(title.isNotEmpty()) { "Reminder title is required." }
            require(Formatters.isValidIsoDate(reminder.dueDate.trim())) { "Due date must be YYYY-MM-DD." }
            if (isNew) {
                val payload = mapOf(
                    "userId" to uid,
                    "customerId" to reminder.customerId.trim(),
                    "policyId" to reminder.policyId.trim(),
                    "customerNameSnapshot" to reminder.customerNameSnapshot.trim().take(120),
                    "policyNumberSnapshot" to reminder.policyNumberSnapshot.trim().take(40),
                    "title" to title,
                    "reminderType" to reminder.reminderType,
                    "dueDate" to reminder.dueDate.trim(),
                    "leadDaysBefore" to reminder.leadDaysBefore.coerceIn(0L, 90L),
                    "status" to reminder.status,
                    "postponedUntil" to reminder.postponedUntil.trim().take(20),
                    "followUpNote" to reminder.followUpNote.trim().take(500),
                    "notificationScheduled" to reminder.notificationScheduled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
                logAudit(uid, "REMINDER_CREATED", "REMINDER", ref.id, "Created reminder: $title")
            } else {
                val payload = mapOf(
                    "customerId" to reminder.customerId.trim(),
                    "policyId" to reminder.policyId.trim(),
                    "customerNameSnapshot" to reminder.customerNameSnapshot.trim().take(120),
                    "policyNumberSnapshot" to reminder.policyNumberSnapshot.trim().take(40),
                    "title" to title,
                    "reminderType" to reminder.reminderType,
                    "dueDate" to reminder.dueDate.trim(),
                    "leadDaysBefore" to reminder.leadDaysBefore.coerceIn(0L, 90L),
                    "status" to reminder.status,
                    "postponedUntil" to reminder.postponedUntil.trim().take(20),
                    "followUpNote" to reminder.followUpNote.trim().take(500),
                    "notificationScheduled" to reminder.notificationScheduled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(payload).await()
                logAudit(uid, "REMINDER_UPDATED", "REMINDER", ref.id, "Updated reminder: $title (${reminder.status})")
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateReminderStatus(
        uid: String,
        reminder: Reminder,
        status: ReminderStatus,
        postponedUntil: String = "",
        followUpNote: String = reminder.followUpNote,
    ): Result<Unit> {
        val path = "users/$uid/reminders/${reminder.id}"
        return runWrite(uid, OperationType.UPDATE, path) {
            val payload = mapOf(
                "status" to status.name,
                "postponedUntil" to postponedUntil.trim().take(20),
                "followUpNote" to followUpNote.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            remindersCol(uid).document(reminder.id).update(payload).await()
            logAudit(
                uid,
                "REMINDER_${status.name}",
                "REMINDER",
                reminder.id,
                "Marked '${reminder.title}' as ${status.label} (payment not auto-marked)"
            )
        }
    }

    suspend fun generateDueRemindersForPolicy(
        uid: String,
        policy: Policy,
        leadDays: List<Int>,
        overdueFollowUpEnabled: Boolean,
    ): Result<List<Reminder>> {
        val path = "users/$uid/reminders"
        return try {
            requireUserId(uid)
            val created = mutableListOf<Reminder>()
            val existingForPolicy = remindersCol(uid)
                .whereEqualTo("policyId", policy.id)
                .get()
                .await()
                .toObjects(Reminder::class.java)
            val existingKeys = existingForPolicy.map { "${it.dueDate}_${it.leadDaysBefore}_${it.reminderType}" }.toSet()

            leadDays.distinct().sortedDescending().forEach { lead ->
                val triggerDate = Formatters.offsetDaysIso(policy.nextDueDate, -lead)
                val key = "${triggerDate}_${lead}_${ReminderType.PREMIUM_DUE.name}"
                if (key !in existingKeys) {
                    val label = if (lead == 0) "Premium due today" else "Premium due in $lead days"
                    val title = "$label • ${policy.policyNumber}".take(160)
                    val ref = remindersCol(uid).document()
                    val payload = mapOf(
                        "userId" to uid,
                        "customerId" to policy.customerId,
                        "policyId" to policy.id,
                        "customerNameSnapshot" to policy.customerNameSnapshot.take(120),
                        "policyNumberSnapshot" to policy.policyNumber.take(40),
                        "title" to title,
                        "reminderType" to ReminderType.PREMIUM_DUE.name,
                        "dueDate" to triggerDate,
                        "leadDaysBefore" to lead.toLong(),
                        "status" to ReminderStatus.PENDING.name,
                        "postponedUntil" to "",
                        "followUpNote" to "Policy due on ${policy.nextDueDate}. Confirm payment separately.",
                        "notificationScheduled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    ref.set(payload).await()
                    created += Reminder(
                        id = ref.id,
                        userId = uid,
                        customerId = policy.customerId,
                        policyId = policy.id,
                        customerNameSnapshot = policy.customerNameSnapshot,
                        policyNumberSnapshot = policy.policyNumber,
                        title = title,
                        reminderType = ReminderType.PREMIUM_DUE.name,
                        dueDate = triggerDate,
                        leadDaysBefore = lead.toLong(),
                        status = ReminderStatus.PENDING.name,
                        notificationScheduled = true,
                    )
                }
            }

            if (overdueFollowUpEnabled) {
                val overdueDate = Formatters.offsetDaysIso(policy.nextDueDate, 3)
                val key = "${overdueDate}_0_${ReminderType.OVERDUE_FOLLOW_UP.name}"
                if (key !in existingKeys) {
                    val title = "Overdue check • ${policy.policyNumber}".take(160)
                    val ref = remindersCol(uid).document()
                    val payload = mapOf(
                        "userId" to uid,
                        "customerId" to policy.customerId,
                        "policyId" to policy.id,
                        "customerNameSnapshot" to policy.customerNameSnapshot.take(120),
                        "policyNumberSnapshot" to policy.policyNumber.take(40),
                        "title" to title,
                        "reminderType" to ReminderType.OVERDUE_FOLLOW_UP.name,
                        "dueDate" to overdueDate,
                        "leadDaysBefore" to 0L,
                        "status" to ReminderStatus.PENDING.name,
                        "postponedUntil" to "",
                        "followUpNote" to "Follow up only if payment was not independently verified.",
                        "notificationScheduled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    ref.set(payload).await()
                    created += Reminder(
                        id = ref.id,
                        userId = uid,
                        customerId = policy.customerId,
                        policyId = policy.id,
                        customerNameSnapshot = policy.customerNameSnapshot,
                        policyNumberSnapshot = policy.policyNumber,
                        title = title,
                        reminderType = ReminderType.OVERDUE_FOLLOW_UP.name,
                        dueDate = overdueDate,
                        leadDaysBefore = 0L,
                        status = ReminderStatus.PENDING.name,
                        notificationScheduled = true,
                    )
                }
            }

            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Export & Privacy Erasure ---

    fun buildExportJson(
        profile: AgentProfile?,
        customers: List<Customer>,
        policies: List<Policy>,
        documents: List<ScannedDocument>,
        reminders: List<Reminder>,
        leads: List<com.example.data.model.Lead> = emptyList(),
        tasks: List<com.example.data.model.AgentTask> = emptyList(),
        messageTemplates: List<com.example.data.model.MessageTemplate> = emptyList(),
        messageLogs: List<com.example.data.model.MessageLog> = emptyList(),
        premiumPayments: List<com.example.data.model.PremiumPayment> = emptyList(),
        familyGroups: List<com.example.data.model.FamilyGroup> = emptyList(),
        servicingCases: List<com.example.data.model.ServicingCase> = emptyList(),
        commissionConfigs: List<com.example.data.model.CommissionConfig> = emptyList(),
        commissionEntries: List<com.example.data.model.CommissionEntry> = emptyList(),
        aiActionLogs: List<com.example.data.model.AiActionLog> = emptyList(),
    ): String {
        return com.example.data.util.AgentDataExporter.buildExportJson(
            profile = profile,
            customers = customers,
            policies = policies,
            documents = documents,
            reminders = reminders,
            leads = leads,
            tasks = tasks,
            messageTemplates = messageTemplates,
            messageLogs = messageLogs,
            premiumPayments = premiumPayments,
            familyGroups = familyGroups,
            servicingCases = servicingCases,
            commissionConfigs = commissionConfigs,
            commissionEntries = commissionEntries,
            aiActionLogs = aiActionLogs,
        )
    }

    suspend fun deleteAllUserData(uid: String): Result<Unit> {
        val path = "users/$uid"
        return runWrite(uid, OperationType.DELETE, path) {
            listOf(
                customersCol(uid),
                policiesCol(uid),
                documentsCol(uid),
                remindersCol(uid),
                auditCol(uid),
            ).forEach { col ->
                val docs = col.get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc(uid).delete().await()
        }
    }

    private suspend fun logAudit(
        uid: String,
        eventType: String,
        entityType: String,
        entityId: String,
        summary: String,
    ) {
        try {
            auditCol(uid).document().set(
                mapOf(
                    "userId" to uid,
                    "eventType" to eventType.take(60),
                    "entityType" to entityType.take(40),
                    "entityId" to entityId.take(128),
                    "summary" to summary.take(240),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/audit_events")
        }
    }

    suspend fun recordAuditEvent(uid: String, eventType: String, entityType: String, summary: String) {
        try {
            requireUserId(uid)
            logAudit(uid, eventType, entityType, "", summary)
        } catch (_: Exception) {
            // Non-blocking audit call
        }
    }

    private suspend fun runWrite(
        uid: String,
        op: OperationType,
        path: String,
        block: suspend () -> Unit,
    ): Result<Unit> = try {
        requireUserId(uid)
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
