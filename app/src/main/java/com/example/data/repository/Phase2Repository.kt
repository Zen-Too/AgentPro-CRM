package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AgentTask
import com.example.data.model.Lead
import com.example.data.model.LeadStage
import com.example.data.model.MessageCategory
import com.example.data.model.MessageChannel
import com.example.data.model.MessageLog
import com.example.data.model.MessageLogStatus
import com.example.data.model.MessageTemplate
import com.example.data.model.PremiumPayment
import com.example.data.model.RepeatSchedule
import com.example.data.model.TaskStatus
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

class Phase2Repository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(expectedUid: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing records.")
        check(uid == expectedUid) { "Active agent session changed; refusing cross-user access." }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun leadsCol(uid: String) = userDoc(uid).collection("leads")
    private fun tasksCol(uid: String) = userDoc(uid).collection("tasks")
    private fun templatesCol(uid: String) = userDoc(uid).collection("message_templates")
    private fun messageLogsCol(uid: String) = userDoc(uid).collection("message_logs")
    private fun paymentsCol(uid: String) = userDoc(uid).collection("premium_payments")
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

    fun observeLeads(uid: String): Flow<List<Lead>> = flow {
        requireUserId(uid)
        emitAll(
            leadsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(Lead::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.nextFollowUpDate.ifBlank { "9999-12-31" } }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/leads")
        )
    }

    fun observeTasks(uid: String): Flow<List<AgentTask>> = flow {
        requireUserId(uid)
        emitAll(
            tasksCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(AgentTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dueDate }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/tasks")
        )
    }

    fun observeTemplates(uid: String): Flow<List<MessageTemplate>> = flow {
        requireUserId(uid)
        emitAll(
            templatesCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(MessageTemplate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.title.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/message_templates")
        )
    }

    fun observeMessageLogs(uid: String): Flow<List<MessageLog>> = flow {
        requireUserId(uid)
        emitAll(
            messageLogsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(MessageLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/message_logs")
        )
    }

    fun observePayments(uid: String): Flow<List<PremiumPayment>> = flow {
        requireUserId(uid)
        emitAll(
            paymentsCol(uid).snapshots()
                .map { snap ->
                    snap.toObjects(PremiumPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.paidDate }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/premium_payments")
        )
    }

    // --- Leads ---

    suspend fun saveLead(uid: String, lead: Lead): Result<String> {
        val isNew = lead.id.isBlank()
        val ref = if (isNew) leadsCol(uid).document() else leadsCol(uid).document(lead.id)
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            requireUserId(uid)
            val name = lead.fullName.trim().take(120)
            require(name.isNotEmpty()) { "Lead name is required." }
            if (lead.nextFollowUpDate.isNotBlank()) {
                require(Formatters.isValidIsoDate(lead.nextFollowUpDate.trim())) {
                    "Follow-up date must be YYYY-MM-DD."
                }
            }
            if (isNew) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to name,
                        "mobile" to lead.mobile.trim().take(20),
                        "email" to lead.email.trim().take(160),
                        "source" to lead.source.trim().take(80),
                        "stage" to lead.stage,
                        "priority" to lead.priority,
                        "nextFollowUpDate" to lead.nextFollowUpDate.trim().take(20),
                        "assignedAgentName" to lead.assignedAgentName.trim().take(100),
                        "notes" to lead.notes.trim().take(1000),
                        "interactionHistory" to lead.interactionHistory.trim().take(3000),
                        "convertedCustomerId" to lead.convertedCustomerId.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                logAudit(uid, "LEAD_CREATED", "LEAD", ref.id, "Added lead: $name")
            } else {
                ref.update(
                    mapOf(
                        "fullName" to name,
                        "mobile" to lead.mobile.trim().take(20),
                        "email" to lead.email.trim().take(160),
                        "source" to lead.source.trim().take(80),
                        "stage" to lead.stage,
                        "priority" to lead.priority,
                        "nextFollowUpDate" to lead.nextFollowUpDate.trim().take(20),
                        "assignedAgentName" to lead.assignedAgentName.trim().take(100),
                        "notes" to lead.notes.trim().take(1000),
                        "interactionHistory" to lead.interactionHistory.trim().take(3000),
                        "convertedCustomerId" to lead.convertedCustomerId.trim(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                logAudit(uid, "LEAD_UPDATED", "LEAD", ref.id, "Updated lead $name (${lead.stage})")
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, ref.path)
            Result.failure(e)
        }
    }

    suspend fun appendLeadInteraction(uid: String, lead: Lead, entry: String): Result<Unit> {
        val clean = entry.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Enter an interaction note."))
        val stamped = "[${Formatters.todayIso()}] $clean"
        val updatedHistory = listOf(stamped, lead.interactionHistory).filter { it.isNotBlank() }.joinToString("\n").take(3000)
        return try {
            requireUserId(uid)
            leadsCol(uid).document(lead.id).update(
                mapOf("interactionHistory" to updatedHistory, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            logAudit(uid, "LEAD_INTERACTION", "LEAD", lead.id, "Logged interaction on ${lead.fullName}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/leads/${lead.id}")
            Result.failure(e)
        }
    }

    suspend fun markLeadConverted(uid: String, lead: Lead, customerId: String): Result<Unit> {
        return try {
            requireUserId(uid)
            val stamped = "[${Formatters.todayIso()}] Converted to client record ($customerId)"
            val updatedHistory = listOf(stamped, lead.interactionHistory).filter { it.isNotBlank() }.joinToString("\n").take(3000)
            leadsCol(uid).document(lead.id).update(
                mapOf(
                    "stage" to LeadStage.CONVERTED.name,
                    "convertedCustomerId" to customerId,
                    "interactionHistory" to updatedHistory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit(uid, "LEAD_CONVERTED", "LEAD", lead.id, "Converted lead ${lead.fullName} to client")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/leads/${lead.id}")
            Result.failure(e)
        }
    }

    // --- Daily Tasks ---

    suspend fun saveTask(uid: String, task: AgentTask): Result<String> {
        val isNew = task.id.isBlank()
        val ref = if (isNew) tasksCol(uid).document() else tasksCol(uid).document(task.id)
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            requireUserId(uid)
            val title = task.title.trim().take(160)
            require(title.isNotEmpty()) { "Task title is required." }
            require(Formatters.isValidIsoDate(task.dueDate.trim())) { "Due date must be YYYY-MM-DD." }
            if (isNew) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "customerId" to task.customerId.trim(),
                        "policyId" to task.policyId.trim(),
                        "leadId" to task.leadId.trim(),
                        "customerNameSnapshot" to task.customerNameSnapshot.trim().take(120),
                        "policyNumberSnapshot" to task.policyNumberSnapshot.trim().take(40),
                        "title" to title,
                        "taskType" to task.taskType,
                        "dueDate" to task.dueDate.trim(),
                        "priority" to task.priority,
                        "repeatSchedule" to task.repeatSchedule,
                        "notes" to task.notes.trim().take(1000),
                        "status" to task.status,
                        "completedAtIso" to task.completedAtIso.trim().take(20),
                        "notificationScheduled" to task.notificationScheduled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                logAudit(uid, "TASK_CREATED", "TASK", ref.id, "Created task: $title")
            } else {
                ref.update(
                    mapOf(
                        "customerId" to task.customerId.trim(),
                        "policyId" to task.policyId.trim(),
                        "leadId" to task.leadId.trim(),
                        "customerNameSnapshot" to task.customerNameSnapshot.trim().take(120),
                        "policyNumberSnapshot" to task.policyNumberSnapshot.trim().take(40),
                        "title" to title,
                        "taskType" to task.taskType,
                        "dueDate" to task.dueDate.trim(),
                        "priority" to task.priority,
                        "repeatSchedule" to task.repeatSchedule,
                        "notes" to task.notes.trim().take(1000),
                        "status" to task.status,
                        "completedAtIso" to task.completedAtIso.trim().take(20),
                        "notificationScheduled" to task.notificationScheduled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                logAudit(uid, "TASK_UPDATED", "TASK", ref.id, "Updated task: $title")
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskComplete(uid: String, task: AgentTask): Result<AgentTask?> {
        val nextDone = task.statusEnum != TaskStatus.COMPLETED
        return try {
            requireUserId(uid)
            val today = Formatters.todayIso()
            tasksCol(uid).document(task.id).update(
                mapOf(
                    "status" to if (nextDone) TaskStatus.COMPLETED.name else TaskStatus.PENDING.name,
                    "completedAtIso" to if (nextDone) today else "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            var spawned: AgentTask? = null
            if (nextDone && task.repeatEnum != RepeatSchedule.NONE) {
                val nextDate = Formatters.nextRecurringDate(task.dueDate, task.repeatEnum)
                if (nextDate != null) {
                    val copy = task.copy(
                        id = "",
                        dueDate = nextDate,
                        status = TaskStatus.PENDING.name,
                        completedAtIso = "",
                    )
                    val newId = saveTask(uid, copy).getOrNull()
                    if (newId != null) {
                        spawned = copy.copy(id = newId)
                    }
                }
            }
            logAudit(uid, if (nextDone) "TASK_COMPLETED" else "TASK_REOPENED", "TASK", task.id, "${if (nextDone) "Completed" else "Reopened"} task: ${task.title}")
            Result.success(spawned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/tasks/${task.id}")
            Result.failure(e)
        }
    }

    // --- Default Compliant Templates ---

    suspend fun ensureDefaultTemplates(uid: String): Result<Unit> {
        return try {
            requireUserId(uid)
            val existing = templatesCol(uid).limit(1).get().await()
            if (existing.isEmpty) {
                val defaults = listOf(
                    MessageTemplate(
                        title = "Premium Due Reminder",
                        category = MessageCategory.PREMIUM_REMINDER.name,
                        channel = MessageChannel.WHATSAPP.name,
                        body = "Dear {{name}}, this is a courteous reminder that the premium of {{amount}} for policy {{policyNo}} is scheduled on {{dueDate}}. Please verify on your official insurer portal before paying.",
                        promotional = false,
                        approved = true,
                    ),
                    MessageTemplate(
                        title = "Payment Follow-up",
                        category = MessageCategory.PAYMENT_FOLLOW_UP.name,
                        channel = MessageChannel.SMS.name,
                        body = "Hi {{name}}, checking in regarding your scheduled premium of {{amount}} for policy {{policyNo}} (due {{dueDate}}). Ignore if already paid.",
                        promotional = false,
                        approved = true,
                    ),
                    MessageTemplate(
                        title = "Birthday Wishes",
                        category = MessageCategory.BIRTHDAY.name,
                        channel = MessageChannel.WHATSAPP.name,
                        body = "Warm birthday wishes, {{name}}! Wishing you good health, peace, and prosperity in the year ahead.",
                        promotional = false,
                        approved = true,
                    ),
                    MessageTemplate(
                        title = "Anniversary Wishes",
                        category = MessageCategory.ANNIVERSARY.name,
                        channel = MessageChannel.WHATSAPP.name,
                        body = "Happy Anniversary, {{name}}! Wishing you and your family continued happiness and togetherness.",
                        promotional = false,
                        approved = true,
                    ),
                    MessageTemplate(
                        title = "Policy Maturity Notice",
                        category = MessageCategory.MATURITY_REMINDER.name,
                        channel = MessageChannel.BOTH.name,
                        body = "Dear {{name}}, policy {{policyNo}} shows an upcoming maturity date of {{dueDate}} in our records. Please reach out to review required claim documents.",
                        promotional = false,
                        approved = true,
                    ),
                    MessageTemplate(
                        title = "Revival Assistance",
                        category = MessageCategory.REVIVAL_FOLLOW_UP.name,
                        channel = MessageChannel.BOTH.name,
                        body = "Dear {{name}}, policy {{policyNo}} is marked lapsed in our notes. If you would like information about revival options, please reply at your convenience.",
                        promotional = false,
                        approved = true,
                    ),
                )
                defaults.forEach { saveTemplate(uid, it) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/message_templates")
            Result.failure(e)
        }
    }

    suspend fun saveTemplate(uid: String, template: MessageTemplate): Result<String> {
        val isNew = template.id.isBlank()
        val ref = if (isNew) templatesCol(uid).document() else templatesCol(uid).document(template.id)
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            requireUserId(uid)
            val title = template.title.trim().take(100)
            val body = template.body.trim().take(1500)
            require(title.isNotEmpty() && body.isNotEmpty()) { "Template title and body are required." }
            if (isNew) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title,
                        "category" to template.category,
                        "channel" to template.channel,
                        "body" to body,
                        "dltTemplateId" to template.dltTemplateId.trim().take(60),
                        "promotional" to template.promotional,
                        "approved" to template.approved,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to title,
                        "category" to template.category,
                        "channel" to template.channel,
                        "body" to body,
                        "dltTemplateId" to template.dltTemplateId.trim().take(60),
                        "promotional" to template.promotional,
                        "approved" to template.approved,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, ref.path)
            Result.failure(e)
        }
    }

    // --- Communication Logs ---

    suspend fun logMessageAction(uid: String, log: MessageLog): Result<String> {
        val ref = messageLogsCol(uid).document()
        return try {
            requireUserId(uid)
            ref.set(
                mapOf(
                    "userId" to uid,
                    "customerId" to log.customerId.trim(),
                    "customerNameSnapshot" to log.customerNameSnapshot.trim().take(120),
                    "policyNumberSnapshot" to log.policyNumberSnapshot.trim().take(40),
                    "channel" to log.channel,
                    "templateTitle" to log.templateTitle.trim().take(100),
                    "bodyPreview" to log.bodyPreview.trim().take(1500),
                    "consentVerified" to log.consentVerified,
                    "status" to log.status,
                    "statusNote" to log.statusNote.trim().take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit(uid, "MESSAGE_${log.status}", "MESSAGE", ref.id, "${log.channel} to ${log.customerNameSnapshot} (${log.status})")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateMessageLogStatus(uid: String, logId: String, status: MessageLogStatus, note: String): Result<Unit> {
        return try {
            requireUserId(uid)
            messageLogsCol(uid).document(logId).update(
                mapOf(
                    "status" to status.name,
                    "statusNote" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/message_logs/$logId")
            Result.failure(e)
        }
    }

    // --- Confirmed Paid Premium Ledger ---

    suspend fun recordConfirmedPayment(uid: String, payment: PremiumPayment): Result<String> {
        val ref = paymentsCol(uid).document()
        return try {
            requireUserId(uid)
            require(payment.customerId.isNotBlank() && payment.policyId.isNotBlank()) { "Client and policy are required." }
            require(payment.amountPaid > 0L) { "Paid amount must be greater than zero." }
            require(Formatters.isValidIsoDate(payment.paidDate.trim())) { "Paid date must be YYYY-MM-DD." }
            ref.set(
                mapOf(
                    "userId" to uid,
                    "customerId" to payment.customerId.trim(),
                    "policyId" to payment.policyId.trim(),
                    "customerNameSnapshot" to payment.customerNameSnapshot.trim().take(120),
                    "policyNumberSnapshot" to payment.policyNumberSnapshot.trim().take(40),
                    "amountPaid" to payment.amountPaid,
                    "paidDate" to payment.paidDate.trim(),
                    "receiptNumber" to payment.receiptNumber.trim().take(80),
                    "paymentMode" to payment.paymentMode,
                    "notes" to payment.notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit(uid, "PAYMENT_CONFIRMED", "PAYMENT", ref.id, "Logged confirmed payment ₹${payment.amountPaid} for #${payment.policyNumberSnapshot}")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllPhase2Data(uid: String) {
        listOf(leadsCol(uid), tasksCol(uid), templatesCol(uid), messageLogsCol(uid), paymentsCol(uid)).forEach { col ->
            val docs = col.get().await().documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    private suspend fun logAudit(uid: String, eventType: String, entityType: String, entityId: String, summary: String) {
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
}
