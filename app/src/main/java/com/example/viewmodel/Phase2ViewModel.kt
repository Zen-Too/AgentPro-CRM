package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.AgentTask
import com.example.data.model.ContactMode
import com.example.data.model.Customer
import com.example.data.model.EngagementEvent
import com.example.data.model.Lead
import com.example.data.model.LeadStage
import com.example.data.model.MessageCategory
import com.example.data.model.MessageChannel
import com.example.data.model.MessageLog
import com.example.data.model.MessageLogStatus
import com.example.data.model.MessageTemplate
import com.example.data.model.Policy
import com.example.data.model.PolicyStatus
import com.example.data.model.PremiumPayment
import com.example.data.model.UiState
import com.example.data.reminders.ReminderScheduler
import com.example.data.repository.AgentCrmRepository
import com.example.data.repository.Phase2Repository
import com.example.data.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class Phase2ViewModel(
    private val phase2Repo: Phase2Repository,
    private val crmRepo: AgentCrmRepository,
    private val reminderScheduler: ReminderScheduler,
    val currentUserId: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val leadsState: StateFlow<UiState<List<Lead>>> =
        phase2Repo.observeLeads(currentUserId).asUiState("leads")

    val tasksState: StateFlow<UiState<List<AgentTask>>> =
        phase2Repo.observeTasks(currentUserId).asUiState("tasks")

    val templatesState: StateFlow<UiState<List<MessageTemplate>>> =
        phase2Repo.observeTemplates(currentUserId).asUiState("message_templates")

    val messageLogsState: StateFlow<UiState<List<MessageLog>>> =
        phase2Repo.observeMessageLogs(currentUserId).asUiState("message_logs")

    val paymentsState: StateFlow<UiState<List<PremiumPayment>>> =
        phase2Repo.observePayments(currentUserId).asUiState("premium_payments")

    init {
        viewModelScope.launch {
            phase2Repo.ensureDefaultTemplates(currentUserId)
                .onFailure { Log.w(TAG, "Default templates check failed", it) }
        }
    }

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    private fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    // --- Leads ---

    fun saveLead(lead: Lead, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            phase2Repo.saveLead(currentUserId, lead)
                .onSuccess { id ->
                    emitMessage(if (lead.id.isBlank()) "Lead added." else "Lead updated.")
                    onSaved(id)
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun appendLeadInteraction(lead: Lead, note: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            phase2Repo.appendLeadInteraction(currentUserId, lead, note)
                .onSuccess {
                    emitMessage("Interaction logged.")
                    onDone()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun convertLeadToCustomer(
        lead: Lead,
        existingCustomerIdToLink: String? = null,
        onConverted: (String) -> Unit,
    ) {
        if (lead.stageEnum == LeadStage.CONVERTED && lead.convertedCustomerId.isNotBlank()) {
            onConverted(lead.convertedCustomerId)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val targetCustomerId: String
            if (!existingCustomerIdToLink.isNullOrBlank()) {
                targetCustomerId = existingCustomerIdToLink
            } else {
                val created = crmRepo.saveCustomer(
                    currentUserId,
                    Customer(
                        userId = currentUserId,
                        fullName = lead.fullName.trim(),
                        mobile = lead.mobile.trim(),
                        email = lead.email.trim(),
                        notes = "Converted from lead (${lead.source.ifBlank { "CRM" }}). ${lead.notes}".trim(),
                        consentCaptured = false,
                        consentNotes = "Confirm client consent after lead conversion.",
                        preferredContactMode = ContactMode.CALL.name,
                    )
                )
                targetCustomerId = created.getOrElse {
                    emitMessage(it.message ?: friendlyFirestoreMessage(it))
                    _isBusy.value = false
                    return@launch
                }
            }
            phase2Repo.markLeadConverted(currentUserId, lead, targetCustomerId)
                .onSuccess {
                    emitMessage("Lead converted to client without re-entering details.")
                    onConverted(targetCustomerId)
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    // --- Daily Tasks ---

    fun saveTask(task: AgentTask, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val schedule = reminderScheduler.hasNotificationPermission()
            phase2Repo.saveTask(currentUserId, task.copy(notificationScheduled = schedule))
                .onSuccess { id ->
                    if (schedule) {
                        reminderScheduler.scheduleTaskReminder(task.copy(id = id))
                    }
                    emitMessage(if (task.id.isBlank()) "Task created." else "Task updated.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun toggleTaskComplete(task: AgentTask) {
        val markingComplete = task.statusEnum != com.example.data.model.TaskStatus.COMPLETED
        viewModelScope.launch {
            phase2Repo.toggleTaskComplete(currentUserId, task)
                .onSuccess { spawned ->
                    if (markingComplete) {
                        reminderScheduler.cancelTaskReminder(task.id)
                    } else {
                        reminderScheduler.scheduleTaskReminder(task.copy(status = com.example.data.model.TaskStatus.PENDING.name))
                    }
                    if (spawned != null) {
                        reminderScheduler.scheduleTaskReminder(spawned)
                        emitMessage("Completed. Next recurring task scheduled for ${Formatters.displayDate(spawned.dueDate)}.")
                    } else {
                        emitMessage(if (!markingComplete) "Task reopened." else "Task completed.")
                    }
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
        }
    }

    // --- Compliant Messaging & Templates ---

    fun saveTemplate(template: MessageTemplate, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            phase2Repo.saveTemplate(currentUserId, template)
                .onSuccess {
                    emitMessage("Template saved.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun recordMessageDispatch(
        customer: Customer,
        policyNumber: String,
        channel: MessageChannel,
        templateTitle: String,
        renderedBody: String,
        promotional: Boolean,
        handedOffToApp: Boolean,
        onLogged: () -> Unit = {},
    ) {
        val consentOk = checkConsent(customer, channel, promotional)
        if (!consentOk.first) {
            emitMessage(consentOk.second)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val status = if (handedOffToApp) MessageLogStatus.HANDED_OFF else MessageLogStatus.QUEUED
            val statusNote = if (handedOffToApp) {
                "Opened device messaging app for manual agent review & send."
            } else {
                "Official WhatsApp/DLT SMS API key not configured; queued safely without faking delivery."
            }
            phase2Repo.logMessageAction(
                currentUserId,
                MessageLog(
                    userId = currentUserId,
                    customerId = customer.id,
                    customerNameSnapshot = customer.fullName,
                    policyNumberSnapshot = policyNumber,
                    channel = channel.name,
                    templateTitle = templateTitle,
                    bodyPreview = renderedBody,
                    consentVerified = true,
                    status = status.name,
                    statusNote = statusNote,
                )
            ).onSuccess {
                emitMessage(
                    if (handedOffToApp) "Logged hand-off (manual send in app)."
                    else "Queued locally in log — connect official API provider to auto-send."
                )
                onLogged()
            }.onFailure { emitMessage(friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun checkConsent(customer: Customer, channel: MessageChannel, promotional: Boolean): Pair<Boolean, String> {
        if (customer.optedOutAll) return false to "Blocked: Client has opted out of all messages."
        val channelOk = when (channel) {
            MessageChannel.WHATSAPP -> customer.whatsappOptIn
            MessageChannel.SMS -> customer.smsOptIn
            MessageChannel.BOTH -> customer.whatsappOptIn || customer.smsOptIn
        }
        if (promotional && !channelOk) {
            return false to "Blocked: Promotional messages require explicit ${channel.label} opt-in."
        }
        if (!channelOk && !customer.consentCaptured) {
            return false to "Blocked: Capture client consent / channel opt-in before sending."
        }
        return true to "Consent verified."
    }

    // --- Confirmed Paid Premium Ledger ---

    fun recordConfirmedPayment(payment: PremiumPayment, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            phase2Repo.recordConfirmedPayment(currentUserId, payment)
                .onSuccess {
                    emitMessage("Confirmed payment logged separately from due schedules.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    // --- Customer Engagement Events ---

    fun buildEngagementEvents(customers: List<Customer>, policies: List<Policy>): List<EngagementEvent> {
        val list = mutableListOf<EngagementEvent>()
        customers.filter { !it.archived }.forEach { c ->
            Formatters.daysUntilNextAnnualDate(c.dob)?.let { days ->
                if (days in 0..45) {
                    list += EngagementEvent(
                        id = "bday_${c.id}",
                        customer = c,
                        category = MessageCategory.BIRTHDAY,
                        title = "Birthday: ${c.fullName}",
                        dateIso = c.dob,
                        daysAway = days,
                    )
                }
            }
            Formatters.daysUntilNextAnnualDate(c.anniversaryDate)?.let { days ->
                if (days in 0..45) {
                    list += EngagementEvent(
                        id = "anniv_${c.id}",
                        customer = c,
                        category = MessageCategory.ANNIVERSARY,
                        title = "Anniversary: ${c.fullName}",
                        dateIso = c.anniversaryDate,
                        daysAway = days,
                    )
                }
            }
        }
        val customerMap = customers.associateBy { it.id }
        policies.forEach { p ->
            val owner = customerMap[p.customerId] ?: return@forEach
            Formatters.daysUntil(p.maturityDate)?.let { days ->
                if (days in 0..90) {
                    list += EngagementEvent(
                        id = "mat_${p.id}",
                        customer = owner,
                        policy = p,
                        category = MessageCategory.MATURITY_REMINDER,
                        title = "Maturity: #${p.policyNumber} (${p.planName})",
                        dateIso = p.maturityDate,
                        daysAway = days,
                    )
                }
            }
            if (p.statusEnum == PolicyStatus.LAPSED) {
                list += EngagementEvent(
                    id = "rev_${p.id}",
                    customer = owner,
                    policy = p,
                    category = MessageCategory.REVIVAL_FOLLOW_UP,
                    title = "Revival follow-up: #${p.policyNumber}",
                    dateIso = p.nextDueDate,
                    daysAway = 0,
                )
            }
        }
        return list.sortedBy { it.daysAway }
    }

    suspend fun wipePhase2Data() {
        phase2Repo.deleteAllPhase2Data(currentUserId)
    }

    companion object {
        private const val TAG = "Phase2ViewModel"
    }
}
