package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ContactMode(val label: String) {
    CALL("Phone Call"),
    SMS("SMS"),
    EMAIL("Email"),
    IN_PERSON("In Person");

    companion object {
        fun fromRaw(raw: String?): ContactMode =
            entries.firstOrNull { it.name == raw } ?: CALL
    }
}

enum class PremiumFrequency(val label: String, val monthsInterval: Int?) {
    MONTHLY("Monthly", 1),
    QUARTERLY("Quarterly", 3),
    HALF_YEARLY("Half-Yearly", 6),
    YEARLY("Yearly", 12),
    SINGLE("Single Premium", null),
    UNKNOWN("Unverified", null);

    companion object {
        fun fromRaw(raw: String?): PremiumFrequency =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class PolicyStatus(val label: String) {
    UNVERIFIED("Unverified"),
    IN_FORCE("In Force"),
    GRACE_PERIOD("Grace Period"),
    PAID_UP("Paid Up"),
    LAPSED("Lapsed"),
    MATURED("Matured"),
    SURRENDERED("Surrendered");

    companion object {
        fun fromRaw(raw: String?): PolicyStatus =
            entries.firstOrNull { it.name == raw } ?: UNVERIFIED
    }
}

enum class DocType(val label: String) {
    PROPOSAL_FORM("Proposal Form"),
    POLICY_BOND("Policy Bond"),
    PREMIUM_RECEIPT("Premium Receipt"),
    KYC_NOTE("KYC Reference"),
    OTHER("Other Document");

    companion object {
        fun fromRaw(raw: String?): DocType =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class OcrStatus(val label: String) {
    NOT_SCANNED("Not Scanned"),
    EXTRACTED_PENDING_REVIEW("Pending Review"),
    VERIFIED_BY_AGENT("Verified"),
    OCR_FAILED("OCR Failed");

    companion object {
        fun fromRaw(raw: String?): OcrStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_SCANNED
    }
}

enum class ReminderType(val label: String) {
    PREMIUM_DUE("Premium Due"),
    OVERDUE_FOLLOW_UP("Overdue Follow-up"),
    DOCUMENT_REVIEW("Document Review"),
    CUSTOMER_TASK("Client Task");

    companion object {
        fun fromRaw(raw: String?): ReminderType =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER_TASK
    }
}

enum class ReminderStatus(val label: String) {
    PENDING("Pending"),
    COMPLETED("Completed"),
    POSTPONED("Postponed"),
    DISMISSED("Dismissed");

    companion object {
        fun fromRaw(raw: String?): ReminderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class AgentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val mobile: String = "",
    val agentCode: String = "",
    val branchName: String = "",
    val leadDaysCsv: String = "15,7,3,0",
    val overdueFollowUpEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val privacyConsentAccepted: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val leadDays: List<Int>
        get() = leadDaysCsv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..90 }
            .distinct()
            .sortedDescending()
            .ifEmpty { listOf(15, 7, 3, 0) }
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val dob: String = "",
    val anniversaryDate: String = "",
    val mobile: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    val consentCaptured: Boolean = false,
    val consentNotes: String = "",
    val whatsappOptIn: Boolean = false,
    val smsOptIn: Boolean = false,
    val optedOutAll: Boolean = false,
    val preferredContactMode: String = ContactMode.CALL.name,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val contactModeEnum: ContactMode get() = ContactMode.fromRaw(preferredContactMode)
}

@Keep
@IgnoreExtraProperties
data class Policy(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerNameSnapshot: String = "",
    val policyNumber: String = "",
    val planName: String = "",
    val planNumber: String = "",
    val sumAssured: Long = 0L,
    val premiumAmount: Long = 0L,
    val frequency: String = PremiumFrequency.UNKNOWN.name,
    val commencementDate: String = "",
    val nextDueDate: String = "",
    val policyTermYears: Long = 0L,
    val premiumPayingTermYears: Long = 0L,
    val maturityDate: String = "",
    val status: String = PolicyStatus.UNVERIFIED.name,
    val nomineeName: String = "",
    val nomineeRelation: String = "",
    val unverifiedFieldsCsv: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val frequencyEnum: PremiumFrequency get() = PremiumFrequency.fromRaw(frequency)
    val statusEnum: PolicyStatus get() = PolicyStatus.fromRaw(status)
    val unverifiedFields: List<String>
        get() = unverifiedFieldsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Keep
@IgnoreExtraProperties
data class ScannedDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val policyId: String = "",
    val docType: String = DocType.PROPOSAL_FORM.name,
    val fileName: String = "",
    val mimeType: String = "",
    val localVaultPath: String = "",
    val sha256Checksum: String = "",
    val ocrStatus: String = OcrStatus.NOT_SCANNED.name,
    val ocrSummary: String = "",
    val uncertainFieldsCsv: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val docTypeEnum: DocType get() = DocType.fromRaw(docType)
    val ocrStatusEnum: OcrStatus get() = OcrStatus.fromRaw(ocrStatus)
    val uncertainFields: List<String>
        get() = uncertainFieldsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Keep
@IgnoreExtraProperties
data class Reminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val policyId: String = "",
    val customerNameSnapshot: String = "",
    val policyNumberSnapshot: String = "",
    val title: String = "",
    val reminderType: String = ReminderType.PREMIUM_DUE.name,
    val dueDate: String = "",
    val leadDaysBefore: Long = 0L,
    val status: String = ReminderStatus.PENDING.name,
    val postponedUntil: String = "",
    val followUpNote: String = "",
    val notificationScheduled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val reminderTypeEnum: ReminderType get() = ReminderType.fromRaw(reminderType)
    val statusEnum: ReminderStatus get() = ReminderStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AuditEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)
