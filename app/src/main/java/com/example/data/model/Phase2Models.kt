package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LeadStage(val label: String) {
    NEW_LEAD("New Lead"),
    CONTACTED("Contacted"),
    INTERESTED("Interested"),
    FOLLOW_UP_REQUIRED("Follow-up Required"),
    PROPOSAL_IN_PROGRESS("Proposal in Progress"),
    PROPOSAL_SUBMITTED("Proposal Submitted"),
    CONVERTED("Converted"),
    NOT_INTERESTED("Not Interested");

    companion object {
        fun fromRaw(raw: String?): LeadStage =
            entries.firstOrNull { it.name == raw } ?: NEW_LEAD
    }
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class TaskType(val label: String) {
    CALL("Call"),
    MEETING("Meeting"),
    DOCUMENT_COLLECTION("Document Collection"),
    MEDICAL_APPOINTMENT("Medical Appointment"),
    PROPOSAL_FOLLOW_UP("Proposal Follow-up"),
    PREMIUM_FOLLOW_UP("Premium Follow-up");

    companion object {
        fun fromRaw(raw: String?): TaskType =
            entries.firstOrNull { it.name == raw } ?: CALL
    }
}

enum class RepeatSchedule(val label: String) {
    NONE("One-time"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly");

    companion object {
        fun fromRaw(raw: String?): RepeatSchedule =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class TaskStatus(val label: String) {
    PENDING("Pending"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class MessageCategory(val label: String) {
    PREMIUM_REMINDER("Premium Reminder"),
    PAYMENT_FOLLOW_UP("Payment Follow-up"),
    BIRTHDAY("Birthday"),
    ANNIVERSARY("Anniversary"),
    MATURITY_REMINDER("Maturity Reminder"),
    REVIVAL_FOLLOW_UP("Revival Follow-up"),
    CUSTOM("Custom Message");

    companion object {
        fun fromRaw(raw: String?): MessageCategory =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

enum class MessageChannel(val label: String) {
    WHATSAPP("WhatsApp"),
    SMS("SMS"),
    BOTH("WhatsApp / SMS");

    companion object {
        fun fromRaw(raw: String?): MessageChannel =
            entries.firstOrNull { it.name == raw } ?: WHATSAPP
    }
}

enum class MessageLogStatus(val label: String) {
    DRAFT("Draft"),
    QUEUED("Queued (API Needed)"),
    HANDED_OFF("Handed Off"),
    SENT("Sent"),
    DELIVERED("Delivered"),
    FAILED("Failed"),
    UNKNOWN("Unknown");

    companion object {
        fun fromRaw(raw: String?): MessageLogStatus =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class PaymentMode(val label: String) {
    UPI("UPI"),
    NET_BANKING("Net Banking"),
    CARD("Card"),
    CHEQUE("Cheque"),
    BRANCH_CASH("Branch / Cash"),
    NACH("NACH / Auto-Debit"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): PaymentMode =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

@Keep
@IgnoreExtraProperties
data class Lead(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val email: String = "",
    val source: String = "",
    val stage: String = LeadStage.NEW_LEAD.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val nextFollowUpDate: String = "",
    val assignedAgentName: String = "",
    val notes: String = "",
    val interactionHistory: String = "",
    val convertedCustomerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val stageEnum: LeadStage get() = LeadStage.fromRaw(stage)
    val priorityEnum: TaskPriority get() = TaskPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class AgentTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val policyId: String = "",
    val leadId: String = "",
    val customerNameSnapshot: String = "",
    val policyNumberSnapshot: String = "",
    val title: String = "",
    val taskType: String = TaskType.CALL.name,
    val dueDate: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val repeatSchedule: String = RepeatSchedule.NONE.name,
    val notes: String = "",
    val status: String = TaskStatus.PENDING.name,
    val completedAtIso: String = "",
    val notificationScheduled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val taskTypeEnum: TaskType get() = TaskType.fromRaw(taskType)
    val priorityEnum: TaskPriority get() = TaskPriority.fromRaw(priority)
    val repeatEnum: RepeatSchedule get() = RepeatSchedule.fromRaw(repeatSchedule)
    val statusEnum: TaskStatus get() = TaskStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class MessageTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = MessageCategory.PREMIUM_REMINDER.name,
    val channel: String = MessageChannel.WHATSAPP.name,
    val body: String = "",
    val dltTemplateId: String = "",
    val promotional: Boolean = false,
    val approved: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: MessageCategory get() = MessageCategory.fromRaw(category)
    val channelEnum: MessageChannel get() = MessageChannel.fromRaw(channel)
}

@Keep
@IgnoreExtraProperties
data class MessageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val customerNameSnapshot: String = "",
    val policyNumberSnapshot: String = "",
    val channel: String = MessageChannel.WHATSAPP.name,
    val templateTitle: String = "",
    val bodyPreview: String = "",
    val consentVerified: Boolean = false,
    val status: String = MessageLogStatus.QUEUED.name,
    val statusNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val channelEnum: MessageChannel get() = MessageChannel.fromRaw(channel)
    val statusEnum: MessageLogStatus get() = MessageLogStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PremiumPayment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String = "",
    val policyId: String = "",
    val customerNameSnapshot: String = "",
    val policyNumberSnapshot: String = "",
    val amountPaid: Long = 0L,
    val paidDate: String = "",
    val receiptNumber: String = "",
    val paymentMode: String = PaymentMode.UPI.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val paymentModeEnum: PaymentMode get() = PaymentMode.fromRaw(paymentMode)
}

data class EngagementEvent(
    val id: String,
    val customer: Customer,
    val policy: Policy? = null,
    val category: MessageCategory,
    val title: String,
    val dateIso: String,
    val daysAway: Int,
)
