package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.AgentProfile
import com.example.data.model.AuditEvent
import com.example.data.model.ContactMode
import com.example.data.model.Customer
import com.example.data.model.DocType
import com.example.data.model.OcrStatus
import com.example.data.model.Policy
import com.example.data.model.PolicyStatus
import com.example.data.model.PremiumFrequency
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.ReminderType
import com.example.data.model.ScannedDocument
import com.example.data.model.UiState
import com.example.data.ocr.DocumentVaultManager
import com.example.data.ocr.OcrExtractedDraft
import com.example.data.ocr.OnDeviceOcrEngine
import com.example.data.ocr.VaultSavedFile
import com.example.data.reminders.ReminderScheduler
import com.example.data.repository.AgentCrmRepository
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

data class ScanSessionState(
    val isProcessing: Boolean = false,
    val docType: DocType = DocType.PROPOSAL_FORM,
    val vaultFile: VaultSavedFile? = null,
    val draft: OcrExtractedDraft? = null,
    val ocrFailedMessage: String? = null,
    val selectedCustomerId: String? = null,
    val matchedCustomerSuggestions: List<Customer> = emptyList(),
)

class CrmViewModel(
    private val repository: AgentCrmRepository,
    private val vaultManager: DocumentVaultManager,
    private val ocrEngine: OnDeviceOcrEngine,
    private val reminderScheduler: ReminderScheduler,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _scanState = MutableStateFlow(ScanSessionState())
    val scanState: StateFlow<ScanSessionState> = _scanState.asStateFlow()

    val profileState: StateFlow<UiState<AgentProfile?>> =
        repository.observeProfile(currentUserId).asUiState("profile")

    val customersState: StateFlow<UiState<List<Customer>>> =
        repository.observeCustomers(currentUserId).asUiState("customers")

    val policiesState: StateFlow<UiState<List<Policy>>> =
        repository.observePolicies(currentUserId).asUiState("policies")

    val documentsState: StateFlow<UiState<List<ScannedDocument>>> =
        repository.observeDocuments(currentUserId).asUiState("documents")

    val remindersState: StateFlow<UiState<List<Reminder>>> =
        repository.observeReminders(currentUserId).asUiState("reminders")

    val auditState: StateFlow<UiState<List<AuditEvent>>> =
        repository.observeAuditEvents(currentUserId).asUiState("audit_events")

    init {
        viewModelScope.launch {
            repository.ensureAgentProfile(currentUserId, initialDisplayName, initialEmail)
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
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
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    private fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    // --- Duplicate Matchers ---

    fun findPotentialDuplicateCustomers(name: String, mobile: String, excludeId: String = ""): List<Customer> {
        val current = (customersState.value as? UiState.Success)?.data.orEmpty()
        val normName = name.trim().lowercase()
        val normDigits = mobile.filter { it.isDigit() }.takeLast(10)
        if (normName.length < 3 && normDigits.length < 8) return emptyList()
        return current.filter { c ->
            if (c.id == excludeId) return@filter false
            val cDigits = c.mobile.filter { it.isDigit() }.takeLast(10)
            val mobileMatch = normDigits.length >= 8 && cDigits.length >= 8 && cDigits == normDigits
            val cName = c.fullName.trim().lowercase()
            val nameMatch = normName.length >= 3 && (
                cName == normName ||
                    cName.contains(normName) ||
                    normName.contains(cName)
                )
            mobileMatch || nameMatch
        }.take(5)
    }

    fun findDuplicatePolicy(policyNumber: String, excludeId: String = ""): Policy? {
        val normalized = policyNumber.trim().uppercase()
        if (normalized.length < 4) return null
        val policies = (policiesState.value as? UiState.Success)?.data.orEmpty()
        return policies.firstOrNull {
            it.id != excludeId && it.policyNumber.trim().uppercase() == normalized
        }
    }

    // --- Mutations ---

    fun updateProfile(profile: AgentProfile, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateAgentProfile(currentUserId, profile)
                .onSuccess {
                    emitMessage("Profile and preferences saved.")
                    onDone()
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun saveCustomer(customer: Customer, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCustomer(currentUserId, customer)
                .onSuccess { id ->
                    emitMessage(if (customer.id.isBlank()) "Client added." else "Client updated.")
                    onSaved(id)
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun toggleArchiveCustomer(customer: Customer) {
        viewModelScope.launch {
            repository.setCustomerArchived(currentUserId, customer, !customer.archived)
                .onSuccess {
                    emitMessage(if (customer.archived) "Client restored." else "Client archived.")
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
        }
    }

    fun savePolicy(
        policy: Policy,
        autoCreateReminders: Boolean,
        onSaved: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (profileState.value as? UiState.Success)?.data
            val leadDays = profile?.leadDays ?: listOf(15, 7, 3, 0)
            val overdueEnabled = profile?.overdueFollowUpEnabled ?: true
            repository.savePolicy(
                uid = currentUserId,
                policy = policy,
                autoCreateReminders = autoCreateReminders,
                leadDays = leadDays,
                overdueFollowUpEnabled = overdueEnabled,
            ).onSuccess { id ->
                if (autoCreateReminders && profile?.notificationsEnabled != false) {
                    emitMessage("Policy saved and reminders created.")
                } else {
                    emitMessage(if (policy.id.isBlank()) "Policy added." else "Policy updated.")
                }
                onSaved(id)
            }.onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun deletePolicy(policy: Policy, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deletePolicy(currentUserId, policy)
                .onSuccess {
                    emitMessage("Policy removed.")
                    onDeleted()
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun generateRemindersForPolicy(policy: Policy) {
        if (!Formatters.isValidIsoDate(policy.nextDueDate)) {
            emitMessage("Add a valid next due date (YYYY-MM-DD) first.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (profileState.value as? UiState.Success)?.data
            val leadDays = profile?.leadDays ?: listOf(15, 7, 3, 0)
            val overdueEnabled = profile?.overdueFollowUpEnabled ?: true
            repository.generateDueRemindersForPolicy(currentUserId, policy, leadDays, overdueEnabled)
                .onSuccess { created ->
                    if (profile?.notificationsEnabled != false) {
                        created.forEach { reminderScheduler.scheduleReminder(it) }
                    }
                    emitMessage(
                        if (created.isEmpty()) "All reminders for this due date already exist."
                        else "Scheduled ${created.size} reminder(s)."
                    )
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun saveCustomReminder(reminder: Reminder, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = (profileState.value as? UiState.Success)?.data
            val shouldSchedule = profile?.notificationsEnabled != false && reminderScheduler.hasNotificationPermission()
            repository.saveReminder(currentUserId, reminder.copy(notificationScheduled = shouldSchedule))
                .onSuccess { id ->
                    if (shouldSchedule) {
                        reminderScheduler.scheduleReminder(reminder.copy(id = id))
                    }
                    emitMessage("Reminder saved.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun updateReminderStatus(
        reminder: Reminder,
        status: ReminderStatus,
        postponedUntil: String = "",
        followUpNote: String = reminder.followUpNote,
    ) {
        viewModelScope.launch {
            repository.updateReminderStatus(currentUserId, reminder, status, postponedUntil, followUpNote)
                .onSuccess {
                    if (status == ReminderStatus.COMPLETED || status == ReminderStatus.DISMISSED) {
                        reminderScheduler.cancelReminder(reminder.id)
                    } else if (status == ReminderStatus.POSTPONED && postponedUntil.isNotBlank()) {
                        reminderScheduler.scheduleReminder(reminder.copy(postponedUntil = postponedUntil))
                    }
                    emitMessage(
                        when (status) {
                            ReminderStatus.COMPLETED -> "Follow-up completed. Premium status was NOT auto-changed."
                            ReminderStatus.POSTPONED -> "Postponed to ${Formatters.displayDate(postponedUntil)}."
                            ReminderStatus.DISMISSED -> "Reminder dismissed."
                            ReminderStatus.PENDING -> "Reminder reopened."
                        }
                    )
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
        }
    }

    fun hasNotificationPermission(): Boolean = reminderScheduler.hasNotificationPermission()

    // --- Document Vault + On-Device OCR ---

    fun setScanDocType(docType: DocType) {
        _scanState.value = _scanState.value.copy(docType = docType)
    }

    fun selectScanCustomer(customerId: String?) {
        _scanState.value = _scanState.value.copy(selectedCustomerId = customerId)
    }

    fun resetScanSession() {
        _scanState.value = ScanSessionState()
    }

    fun createCameraCaptureFile() = vaultManager.createCameraCaptureFile()

    fun processScannedUri(uri: Uri, mimeTypeHint: String? = null, displayNameHint: String? = null) {
        viewModelScope.launch {
            _scanState.value = _scanState.value.copy(isProcessing = true, ocrFailedMessage = null)
            try {
                val savedFile = vaultManager.copyUriToPrivateVault(
                    userId = currentUserId,
                    sourceUri = uri,
                    preferredMimeType = mimeTypeHint,
                    displayNameHint = displayNameHint,
                )
                val bitmap = vaultManager.loadPreviewBitmap(savedFile.localVaultPath, savedFile.mimeType)
                if (bitmap == null) {
                    _scanState.value = _scanState.value.copy(
                        isProcessing = false,
                        vaultFile = savedFile,
                        draft = OcrExtractedDraft(
                            uncertainFields = listOf("customerName", "policyNumber", "planName", "premiumAmount", "nextDueDate")
                        ),
                        ocrFailedMessage = "Saved securely, but preview could not be rendered for OCR. Enter details manually.",
                    )
                    return@launch
                }

                val extracted = try {
                    ocrEngine.extractFromBitmap(bitmap)
                } catch (e: Exception) {
                    Log.w(TAG, "On-device OCR failed", e)
                    OcrExtractedDraft(
                        uncertainFields = listOf("customerName", "policyNumber", "planName", "premiumAmount", "nextDueDate")
                    )
                }
                val suggestions = findPotentialDuplicateCustomers(extracted.customerName, "")
                _scanState.value = _scanState.value.copy(
                    isProcessing = false,
                    vaultFile = savedFile,
                    draft = extracted,
                    selectedCustomerId = null, // Never auto-merge! Require explicit agent confirmation.
                    matchedCustomerSuggestions = suggestions,
                    ocrFailedMessage = if (extracted.rawTextPreview.isBlank()) {
                        "No readable text detected on-device. Please fill or verify fields manually."
                    } else null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save/scan document", e)
                _scanState.value = _scanState.value.copy(
                    isProcessing = false,
                    ocrFailedMessage = "Unable to import document: ${e.localizedMessage ?: "Unknown error"}",
                )
            }
        }
    }

    fun confirmAndSaveScannedRecord(
        docType: DocType,
        customerName: String,
        existingCustomerId: String?,
        policyNumber: String,
        planName: String,
        planNumber: String,
        sumAssured: String,
        premiumAmount: String,
        frequency: PremiumFrequency,
        commencementDate: String,
        nextDueDate: String,
        maturityDate: String,
        policyTermYears: String,
        premiumPayingTermYears: String,
        nomineeName: String,
        nomineeRelation: String,
        uncertainFields: List<String>,
        createReminders: Boolean,
        onSaved: (policyId: String) -> Unit,
    ) {
        val vaultFile = _scanState.value.vaultFile ?: run {
            emitMessage("Capture or upload a document first.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                // 1. Resolve customer (existing ONLY if explicitly confirmed by agent, else create new)
                val customerId: String
                val finalCustomerName: String
                if (!existingCustomerId.isNullOrBlank()) {
                    val existing = (customersState.value as? UiState.Success)?.data
                        ?.firstOrNull { it.id == existingCustomerId }
                    customerId = existingCustomerId
                    finalCustomerName = existing?.fullName ?: customerName.trim().ifBlank { "Client" }
                } else {
                    val cleanName = customerName.trim().ifBlank { "Unverified Client" }
                    val cRes = repository.saveCustomer(
                        currentUserId,
                        Customer(
                            userId = currentUserId,
                            fullName = cleanName,
                            consentCaptured = false,
                            consentNotes = "Created from OCR scan — confirm client consent.",
                            preferredContactMode = ContactMode.CALL.name,
                        )
                    )
                    customerId = cRes.getOrElse {
                        emitMessage(it.message ?: friendlyFirestoreMessage(it))
                        _isBusy.value = false
                        return@launch
                    }
                    finalCustomerName = cleanName
                }

                // 2. Optionally create policy if policyNumber & planName present
                var linkedPolicyId = ""
                if (policyNumber.isNotBlank() && planName.isNotBlank()) {
                    val unverified = buildList {
                        add("status")
                        if (sumAssured.isBlank()) add("sumAssured")
                        if (premiumAmount.isBlank()) add("premiumAmount")
                        if (frequency == PremiumFrequency.UNKNOWN) add("frequency")
                        if (nextDueDate.isBlank()) add("nextDueDate")
                        addAll(uncertainFields)
                    }.distinct().joinToString(",")

                    val profile = (profileState.value as? UiState.Success)?.data
                    val pRes = repository.savePolicy(
                        uid = currentUserId,
                        policy = Policy(
                            userId = currentUserId,
                            customerId = customerId,
                            customerNameSnapshot = finalCustomerName,
                            policyNumber = policyNumber.trim(),
                            planName = planName.trim(),
                            planNumber = planNumber.trim(),
                            sumAssured = sumAssured.filter { it.isDigit() }.toLongOrNull() ?: 0L,
                            premiumAmount = premiumAmount.filter { it.isDigit() }.toLongOrNull() ?: 0L,
                            frequency = frequency.name,
                            commencementDate = commencementDate.trim(),
                            nextDueDate = nextDueDate.trim(),
                            policyTermYears = policyTermYears.filter { it.isDigit() }.toLongOrNull() ?: 0L,
                            premiumPayingTermYears = premiumPayingTermYears.filter { it.isDigit() }.toLongOrNull() ?: 0L,
                            maturityDate = maturityDate.trim(),
                            status = PolicyStatus.UNVERIFIED.name,
                            nomineeName = nomineeName.trim(),
                            nomineeRelation = nomineeRelation.trim(),
                            unverifiedFieldsCsv = unverified,
                            notes = "Verified by agent from OCR scan (${vaultFile.fileName}).",
                        ),
                        autoCreateReminders = createReminders && Formatters.isValidIsoDate(nextDueDate.trim()),
                        leadDays = profile?.leadDays ?: listOf(15, 7, 3, 0),
                        overdueFollowUpEnabled = profile?.overdueFollowUpEnabled ?: true,
                    )
                    linkedPolicyId = pRes.getOrElse {
                        emitMessage(it.message ?: friendlyFirestoreMessage(it))
                        _isBusy.value = false
                        return@launch
                    }
                }

                // 3. Save document record linked to customer & policy
                val docRes = repository.saveDocument(
                    currentUserId,
                    ScannedDocument(
                        userId = currentUserId,
                        customerId = customerId,
                        policyId = linkedPolicyId,
                        docType = docType.name,
                        fileName = vaultFile.fileName,
                        mimeType = vaultFile.mimeType,
                        localVaultPath = vaultFile.localVaultPath,
                        sha256Checksum = vaultFile.sha256Checksum,
                        ocrStatus = OcrStatus.VERIFIED_BY_AGENT.name,
                        ocrSummary = (_scanState.value.draft?.rawTextPreview ?: "").take(1800),
                        uncertainFieldsCsv = uncertainFields.joinToString(","),
                    )
                )
                docRes.onSuccess {
                    emitMessage("Document verified and saved securely.")
                    _scanState.value = ScanSessionState()
                    onSaved(linkedPolicyId)
                }.onFailure {
                    emitMessage(friendlyFirestoreMessage(it))
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- Export & Deletion ---

    fun buildExportPayload(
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
        val profile = (profileState.value as? UiState.Success)?.data
        val customers = (customersState.value as? UiState.Success)?.data.orEmpty()
        val policies = (policiesState.value as? UiState.Success)?.data.orEmpty()
        val documents = (documentsState.value as? UiState.Success)?.data.orEmpty()
        val reminders = (remindersState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.recordAuditEvent(
                currentUserId,
                "DATA_EXPORTED",
                "AGENT",
                "Exported full Phase 1-3 agent data JSON snapshot"
            )
        }
        return repository.buildExportJson(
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

    fun deleteAllDataAndSignOut(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val reminders = (remindersState.value as? UiState.Success)?.data.orEmpty()
            reminders.forEach { reminderScheduler.cancelReminder(it.id) }
            vaultManager.deleteUserVault(currentUserId)
            repository.deleteAllUserData(currentUserId)
                .onSuccess {
                    emitMessage("All agent records and local vault files deleted.")
                    onDeleted()
                }
                .onFailure { emitMessage(friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    companion object {
        private const val TAG = "CrmViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
