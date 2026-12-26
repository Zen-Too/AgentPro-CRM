package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ServicingCaseType(val label: String) {
    REVIVAL("Policy Revival"),
    MATURITY("Maturity Claim"),
    CLAIM_ASSISTANCE("Claim Assistance"),
    MEDICAL("Medical Follow-up"),
    LOAN_FOLLOW_UP("Policy Loan Follow-up");

    companion object {
        fun fromRaw(raw: String?): ServicingCaseType =
            entries.firstOrNull { it.name == raw } ?: REVIVAL
    }
}

enum class ServicingStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    WAITING_DOCS("Waiting for Docs"),
    COMPLETED("Completed"),
    CLOSED("Closed");

    companion object {
        fun fromRaw(raw: String?): ServicingStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class CommissionEntryType(val label: String) {
    FIRST_YEAR("First Year"),
    RENEWAL("Renewal"),
    BONUS("Bonus / Override"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): CommissionEntryType =
            entries.firstOrNull { it.name == raw } ?: FIRST_YEAR
    }
}

enum class AiActionType(val label: String) {
    DAILY_SUMMARY("Daily Summary"),
    GROUNDED_QA("Grounded Q&A"),
    DOC_INTELLIGENCE("Document Intelligence"),
    SUGGESTION_ACCEPTED("Suggestion Accepted"),
    SUGGESTION_DISMISSED("Suggestion Dismissed");

    companion object {
        fun fromRaw(raw: String?): AiActionType =
            entries.firstOrNull { it.name == raw } ?: DAILY_SUMMARY
    }
}

@Keep
@IgnoreExtraProperties
data class FamilyGroup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val familyName: String = "",
    val headCustomerId: String = "",
    val memberCustomerIdsCsv: String = "",
    val memberLabelsCsv: String = "",
    val authorizationConfirmed: Boolean = false,
    val sensitiveDataRestricted: Boolean = true,
    val followUpNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val memberCustomerIds: List<String>
        get() = memberCustomerIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}

@Keep
@IgnoreExtraProperties
data class ServicingCase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val policyId: String = "",
    val customerNameSnapshot: String = "",
    val policyNumberSnapshot: String = "",
    val caseType: String = ServicingCaseType.REVIVAL.name,
    val status: String = ServicingStatus.OPEN.name,
    val title: String = "",
    val targetDate: String = "",
    val documentsReceivedCsv: String = "",
    val pendingItemsCsv: String = "",
    val restrictedSensitive: Boolean = false,
    val agentNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val caseTypeEnum: ServicingCaseType get() = ServicingCaseType.fromRaw(caseType)
    val statusEnum: ServicingStatus get() = ServicingStatus.fromRaw(status)
    val documentsReceived: List<String>
        get() = documentsReceivedCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val pendingItems: List<String>
        get() = pendingItemsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Keep
@IgnoreExtraProperties
data class CommissionConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planCategory: String = "",
    val firstYearRatePct: Double = 0.0,
    val renewalRatePct: Double = 0.0,
    val sourceNote: String = "",
    val effectiveFromIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommissionEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val policyId: String = "",
    val policyNumberSnapshot: String = "",
    val customerNameSnapshot: String = "",
    val amountCredited: Long = 0L,
    val creditedDate: String = "",
    val entryType: String = CommissionEntryType.FIRST_YEAR.name,
    val statementRef: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val entryTypeEnum: CommissionEntryType get() = CommissionEntryType.fromRaw(entryType)
}

@Keep
@IgnoreExtraProperties
data class AiActionLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actionType: String = AiActionType.DAILY_SUMMARY.name,
    val promptSummary: String = "",
    val responseSummary: String = "",
    val modelUsed: String = "",
    val humanConfirmed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val actionTypeEnum: AiActionType get() = AiActionType.fromRaw(actionType)
}

// --- AI Output Domain Models (Parsed from Structured JSON) ---

data class AiPriorityAction(
    val title: String,
    val category: String,
    val reason: String,
    val urgency: String,
)

data class AiDailySummaryResult(
    val overview: String,
    val highlights: List<String>,
    val missingOrUnverified: List<String>,
    val prioritizedActions: List<AiPriorityAction>,
    val disclaimer: String,
    val modelUsed: String,
)

data class DocumentIntelligenceResult(
    val suggestedDocType: String,
    val confidenceNote: String,
    val suggestedCustomerMatch: String,
    val suggestedPolicyMatch: String,
    val detectedConflicts: List<String>,
    val reviewWarning: String,
    val modelUsed: String,
)

data class AiChatMessage(
    val role: String, // "user" or "model"
    val text: String,
)

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Streaming(val partialText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}
