package com.example.data.repository

import com.example.data.model.AiActionLog
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionEntry
import com.example.data.model.FamilyGroup
import com.example.data.model.ServicingCase
import com.example.data.util.Formatters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class Phase3Repository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun userRoot(userId: String) = db.collection("users").document(userId)

    private fun requireUid(userId: String): String {
        val current = auth.currentUser?.uid
        require(!current.isNullOrBlank() && current == userId) { "Session expired. Please sign in again." }
        return current
    }

    private suspend fun <T> safeOp(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- Real-Time Streams (ESTIMATE server timestamps) ---

    fun observeFamilyGroups(userId: String): Flow<List<FamilyGroup>> =
        userRoot(userId).collection("family_groups")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(FamilyGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            }

    fun observeServicingCases(userId: String): Flow<List<ServicingCase>> =
        userRoot(userId).collection("servicing_cases")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(ServicingCase::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            }

    fun observeCommissionConfigs(userId: String): Flow<List<CommissionConfig>> =
        userRoot(userId).collection("commission_configs")
            .orderBy("planCategory", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(CommissionConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            }

    fun observeCommissionEntries(userId: String): Flow<List<CommissionEntry>> =
        userRoot(userId).collection("commission_entries")
            .orderBy("creditedDate", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(CommissionEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            }

    fun observeAiActionLogs(userId: String): Flow<List<AiActionLog>> =
        userRoot(userId).collection("ai_action_logs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(AiActionLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            }

    // --- Family Groups ---

    suspend fun saveFamilyGroup(userId: String, group: FamilyGroup): Result<String> = safeOp {
        val uid = requireUid(userId)
        require(group.familyName.trim().isNotEmpty()) { "Family group name is required." }
        require(group.headCustomerId.trim().isNotEmpty()) { "Select a head of family client." }
        val col = userRoot(uid).collection("family_groups")
        if (group.id.isBlank()) {
            val docRef = col.document()
            docRef.set(
                hashMapOf(
                    "userId" to uid,
                    "familyName" to group.familyName.trim(),
                    "headCustomerId" to group.headCustomerId.trim(),
                    "memberCustomerIdsCsv" to group.memberCustomerIdsCsv.trim(),
                    "memberLabelsCsv" to group.memberLabelsCsv.trim(),
                    "authorizationConfirmed" to group.authorizationConfirmed,
                    "sensitiveDataRestricted" to group.sensitiveDataRestricted,
                    "followUpNotes" to group.followUpNotes.trim(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            docRef.id
        } else {
            col.document(group.id).update(
                hashMapOf<String, Any>(
                    "familyName" to group.familyName.trim(),
                    "headCustomerId" to group.headCustomerId.trim(),
                    "memberCustomerIdsCsv" to group.memberCustomerIdsCsv.trim(),
                    "memberLabelsCsv" to group.memberLabelsCsv.trim(),
                    "authorizationConfirmed" to group.authorizationConfirmed,
                    "sensitiveDataRestricted" to group.sensitiveDataRestricted,
                    "followUpNotes" to group.followUpNotes.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            group.id
        }
    }

    // --- Servicing Trackers ---

    suspend fun saveServicingCase(userId: String, item: ServicingCase): Result<String> = safeOp {
        val uid = requireUid(userId)
        require(item.title.trim().isNotEmpty()) { "Servicing case title is required." }
        if (item.targetDate.isNotBlank()) {
            require(Formatters.isValidIsoDate(item.targetDate.trim())) { "Target date must be YYYY-MM-DD." }
        }
        val col = userRoot(uid).collection("servicing_cases")
        if (item.id.isBlank()) {
            val docRef = col.document()
            docRef.set(
                hashMapOf(
                    "userId" to uid,
                    "customerId" to item.customerId.trim(),
                    "policyId" to item.policyId.trim(),
                    "customerNameSnapshot" to item.customerNameSnapshot.trim(),
                    "policyNumberSnapshot" to item.policyNumberSnapshot.trim(),
                    "caseType" to item.caseType,
                    "status" to item.status,
                    "title" to item.title.trim(),
                    "targetDate" to item.targetDate.trim(),
                    "documentsReceivedCsv" to item.documentsReceivedCsv.trim(),
                    "pendingItemsCsv" to item.pendingItemsCsv.trim(),
                    "restrictedSensitive" to item.restrictedSensitive,
                    "agentNotes" to item.agentNotes.trim(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            docRef.id
        } else {
            col.document(item.id).update(
                hashMapOf<String, Any>(
                    "customerId" to item.customerId.trim(),
                    "policyId" to item.policyId.trim(),
                    "customerNameSnapshot" to item.customerNameSnapshot.trim(),
                    "policyNumberSnapshot" to item.policyNumberSnapshot.trim(),
                    "caseType" to item.caseType,
                    "status" to item.status,
                    "title" to item.title.trim(),
                    "targetDate" to item.targetDate.trim(),
                    "documentsReceivedCsv" to item.documentsReceivedCsv.trim(),
                    "pendingItemsCsv" to item.pendingItemsCsv.trim(),
                    "restrictedSensitive" to item.restrictedSensitive,
                    "agentNotes" to item.agentNotes.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            item.id
        }
    }

    // --- Commission Rate Configs & Actual Credited Entries ---

    suspend fun ensureDefaultCommissionConfigs(userId: String): Result<Unit> = safeOp {
        val uid = requireUid(userId)
        val col = userRoot(uid).collection("commission_configs")
        val existing = col.limit(1).get().await()
        if (!existing.isEmpty) return@safeOp

        val defaults = listOf(
            CommissionConfig(
                planCategory = "Endowment / Savings",
                firstYearRatePct = 25.0,
                renewalRatePct = 5.0,
                sourceNote = "Agent-editable placeholder — update with verified current table",
                effectiveFromIso = "2026-04-01",
            ),
            CommissionConfig(
                planCategory = "Whole Life / Umang",
                firstYearRatePct = 25.0,
                renewalRatePct = 5.0,
                sourceNote = "Agent-editable placeholder — update with verified current table",
                effectiveFromIso = "2026-04-01",
            ),
            CommissionConfig(
                planCategory = "Term / Protection",
                firstYearRatePct = 20.0,
                renewalRatePct = 5.0,
                sourceNote = "Agent-editable placeholder — update with verified current table",
                effectiveFromIso = "2026-04-01",
            ),
        )
        defaults.forEach { cfg ->
            col.document().set(
                hashMapOf(
                    "userId" to uid,
                    "planCategory" to cfg.planCategory,
                    "firstYearRatePct" to cfg.firstYearRatePct,
                    "renewalRatePct" to cfg.renewalRatePct,
                    "sourceNote" to cfg.sourceNote,
                    "effectiveFromIso" to cfg.effectiveFromIso,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun saveCommissionConfig(userId: String, config: CommissionConfig): Result<String> = safeOp {
        val uid = requireUid(userId)
        require(config.planCategory.trim().isNotEmpty()) { "Plan category is required." }
        if (config.effectiveFromIso.isNotBlank()) {
            require(Formatters.isValidIsoDate(config.effectiveFromIso.trim())) { "Effective date must be YYYY-MM-DD." }
        }
        val col = userRoot(uid).collection("commission_configs")
        if (config.id.isBlank()) {
            val docRef = col.document()
            docRef.set(
                hashMapOf(
                    "userId" to uid,
                    "planCategory" to config.planCategory.trim(),
                    "firstYearRatePct" to config.firstYearRatePct.coerceIn(0.0, 60.0),
                    "renewalRatePct" to config.renewalRatePct.coerceIn(0.0, 30.0),
                    "sourceNote" to config.sourceNote.trim(),
                    "effectiveFromIso" to config.effectiveFromIso.trim(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            docRef.id
        } else {
            col.document(config.id).update(
                hashMapOf<String, Any>(
                    "planCategory" to config.planCategory.trim(),
                    "firstYearRatePct" to config.firstYearRatePct.coerceIn(0.0, 60.0),
                    "renewalRatePct" to config.renewalRatePct.coerceIn(0.0, 30.0),
                    "sourceNote" to config.sourceNote.trim(),
                    "effectiveFromIso" to config.effectiveFromIso.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            config.id
        }
    }

    suspend fun saveCommissionEntry(userId: String, entry: CommissionEntry): Result<String> = safeOp {
        val uid = requireUid(userId)
        require(entry.amountCredited > 0L) { "Credited commission must be greater than zero." }
        require(Formatters.isValidIsoDate(entry.creditedDate.trim())) { "Credited date must be YYYY-MM-DD." }
        val col = userRoot(uid).collection("commission_entries")
        val docRef = if (entry.id.isBlank()) col.document() else col.document(entry.id)
        if (entry.id.isBlank()) {
            docRef.set(
                hashMapOf(
                    "userId" to uid,
                    "policyId" to entry.policyId.trim(),
                    "policyNumberSnapshot" to entry.policyNumberSnapshot.trim(),
                    "customerNameSnapshot" to entry.customerNameSnapshot.trim(),
                    "amountCredited" to entry.amountCredited,
                    "creditedDate" to entry.creditedDate.trim(),
                    "entryType" to entry.entryType,
                    "statementRef" to entry.statementRef.trim(),
                    "notes" to entry.notes.trim(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            docRef.update(
                hashMapOf<String, Any>(
                    "policyId" to entry.policyId.trim(),
                    "policyNumberSnapshot" to entry.policyNumberSnapshot.trim(),
                    "customerNameSnapshot" to entry.customerNameSnapshot.trim(),
                    "amountCredited" to entry.amountCredited,
                    "creditedDate" to entry.creditedDate.trim(),
                    "entryType" to entry.entryType,
                    "statementRef" to entry.statementRef.trim(),
                    "notes" to entry.notes.trim(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        docRef.id
    }

    // --- Append-Only AI Action Audit Log ---

    suspend fun logAiAction(userId: String, log: AiActionLog): Result<Unit> = safeOp {
        val uid = requireUid(userId)
        userRoot(uid).collection("ai_action_logs").document().set(
            hashMapOf(
                "userId" to uid,
                "actionType" to log.actionType,
                "promptSummary" to log.promptSummary.take(500),
                "responseSummary" to log.responseSummary.take(1500),
                "modelUsed" to log.modelUsed.take(80),
                "humanConfirmed" to log.humanConfirmed,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    // --- Right-to-Erasure Wipe ---

    suspend fun deleteAllPhase3Data(userId: String): Result<Unit> = safeOp {
        val uid = requireUid(userId)
        val collections = listOf("family_groups", "servicing_cases", "commission_configs", "commission_entries", "ai_action_logs")
        collections.forEach { name ->
            val snap = userRoot(uid).collection(name).get().await()
            snap.documents.forEach { doc -> doc.reference.delete().await() }
        }
    }
}
