package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AgentAiAssistant
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.AgentTask
import com.example.data.model.AiActionLog
import com.example.data.model.AiActionType
import com.example.data.model.AiChatMessage
import com.example.data.model.AiDailySummaryResult
import com.example.data.model.AiTaskState
import com.example.data.model.CommissionConfig
import com.example.data.model.CommissionEntry
import com.example.data.model.Customer
import com.example.data.model.DocumentIntelligenceResult
import com.example.data.model.FamilyGroup
import com.example.data.model.Lead
import com.example.data.model.Policy
import com.example.data.model.PolicyStatus
import com.example.data.model.PremiumPayment
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.ScannedDocument
import com.example.data.model.ServicingCase
import com.example.data.model.ServicingCaseType
import com.example.data.model.TaskStatus
import com.example.data.model.UiState
import com.example.data.repository.Phase3Repository
import com.example.data.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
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

class Phase3ViewModel(
    private val repo: Phase3Repository,
    private val aiAssistant: AgentAiAssistant,
    val currentUserId: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val familyGroupsState: StateFlow<UiState<List<FamilyGroup>>> =
        repo.observeFamilyGroups(currentUserId).asUiState("family_groups")

    val servicingCasesState: StateFlow<UiState<List<ServicingCase>>> =
        repo.observeServicingCases(currentUserId).asUiState("servicing_cases")

    val commissionConfigsState: StateFlow<UiState<List<CommissionConfig>>> =
        repo.observeCommissionConfigs(currentUserId).asUiState("commission_configs")

    val commissionEntriesState: StateFlow<UiState<List<CommissionEntry>>> =
        repo.observeCommissionEntries(currentUserId).asUiState("commission_entries")

    val aiLogsState: StateFlow<UiState<List<AiActionLog>>> =
        repo.observeAiActionLogs(currentUserId).asUiState("ai_action_logs")

    private val _dailySummaryState = MutableStateFlow<AiTaskState<AiDailySummaryResult>>(AiTaskState.Idle)
    val dailySummaryState: StateFlow<AiTaskState<AiDailySummaryResult>> = _dailySummaryState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _qaState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val qaState: StateFlow<AiTaskState<String>> = _qaState.asStateFlow()

    private val _docIntelState = MutableStateFlow<AiTaskState<DocumentIntelligenceResult>>(AiTaskState.Idle)
    val docIntelState: StateFlow<AiTaskState<DocumentIntelligenceResult>> = _docIntelState.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureDefaultCommissionConfigs(currentUserId)
                .onFailure { Log.w(TAG, "Default commission configs check failed", it) }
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

    private fun emitMessage(msg: String) {
        _events.tryEmit(msg)
    }

    // --- Minimal Authorized Snapshot Builder (Data Minimization) ---

    fun buildMinimalAuthorizedSnapshot(
        customers: List<Customer>,
        policies: List<Policy>,
        leads: List<Lead>,
        tasks: List<AgentTask>,
        reminders: List<Reminder>,
        documents: List<ScannedDocument>,
        payments: List<PremiumPayment>,
        servicingCases: List<ServicingCase>,
        commissionEntries: List<CommissionEntry>,
    ): String {
        val today = Formatters.todayIso()
        val activeCustomers = customers.filter { !it.archived }
        val overdueTasks = tasks.filter { it.statusEnum == TaskStatus.PENDING && Formatters.isValidIsoDate(it.dueDate) && it.dueDate < today }
        val todayTasks = tasks.filter { it.statusEnum == TaskStatus.PENDING && it.dueDate == today }
        val overdueReminders = reminders.filter {
            val eff = it.postponedUntil.ifBlank { it.dueDate }
            it.statusEnum in listOf(ReminderStatus.PENDING, ReminderStatus.POSTPONED) && eff < today
        }
        val upcomingMaturities = policies.filter {
            val d = Formatters.daysUntil(it.maturityDate)
            d != null && d in 0..90
        }
        val lapsedPolicies = policies.filter { it.statusEnum == PolicyStatus.LAPSED }
        val unverifiedPolicies = policies.filter { it.statusEnum == PolicyStatus.UNVERIFIED || it.unverifiedFields.isNotEmpty() }
        val pendingReviewDocs = documents.filter { it.ocrStatusEnum.name == "EXTRACTED_PENDING_REVIEW" }
        val proposalLeads = leads.filter { it.stageEnum.name in listOf("PROPOSAL_IN_PROGRESS", "PROPOSAL_SUBMITTED") }
        val medicalCases = servicingCases.filter { it.caseTypeEnum == ServicingCaseType.MEDICAL && it.statusEnum.name !in listOf("COMPLETED", "CLOSED") }
        val activeServicing = servicingCases.filter { it.statusEnum.name !in listOf("COMPLETED", "CLOSED") }

        return buildString {
            appendLine("Date: $today")
            appendLine("Active clients count: ${activeCustomers.size}")
            appendLine("Policies tracked: ${policies.size} (Lapsed: ${lapsedPolicies.size}, Unverified fields/status: ${unverifiedPolicies.size})")
            appendLine("Confirmed paid receipts logged: ${payments.size} (Total INR ${payments.sumOf { it.amountPaid }})")
            appendLine("Actual commission entries logged: ${commissionEntries.size} (Total INR ${commissionEntries.sumOf { it.amountCredited }})")
            appendLine("Pending proposal leads: ${proposalLeads.size}")
            if (proposalLeads.isNotEmpty()) {
                appendLine("  Proposals: " + proposalLeads.take(8).joinToString("; ") { "${it.fullName} [${it.stageEnum.label}, follow-up ${it.nextFollowUpDate.ifBlank { "unset" }}]" })
            }
            appendLine("Overdue reminders: ${overdueReminders.size}")
            if (overdueReminders.isNotEmpty()) {
                appendLine("  Overdue reminders: " + overdueReminders.take(8).joinToString("; ") { "${it.title} (${it.customerNameSnapshot}, policy ${it.policyNumberSnapshot.ifBlank { "N/A" }}, due ${it.dueDate})" })
            }
            appendLine("Overdue tasks: ${overdueTasks.size}; Due today tasks: ${todayTasks.size}")
            if (overdueTasks.isNotEmpty() || todayTasks.isNotEmpty()) {
                appendLine("  Tasks: " + (overdueTasks + todayTasks).take(10).joinToString("; ") { "${it.title} [${it.taskTypeEnum.label}, ${it.priorityEnum.label}, due ${it.dueDate}]" })
            }
            appendLine("Upcoming maturities (90d): ${upcomingMaturities.size}")
            if (upcomingMaturities.isNotEmpty()) {
                appendLine("  Maturities: " + upcomingMaturities.take(6).joinToString("; ") { "Policy #${it.policyNumber} (${it.customerNameSnapshot}, matures ${it.maturityDate})" })
            }
            appendLine("Documents pending OCR human review: ${pendingReviewDocs.size}")
            appendLine("Active medical follow-ups (details redacted for privacy): ${medicalCases.size}")
            appendLine("Other open servicing cases: ${activeServicing.size - medicalCases.size}")
            if (activeServicing.isNotEmpty()) {
                appendLine("  Servicing: " + activeServicing.take(8).joinToString("; ") {
                    val label = if (it.restrictedSensitive || it.caseTypeEnum == ServicingCaseType.MEDICAL) "${it.caseTypeEnum.label} [Sensitive Redacted]" else "${it.caseTypeEnum.label}: ${it.title}"
                    "$label (status ${it.statusEnum.label}, target ${it.targetDate.ifBlank { "unset" }})"
                })
            }
        }
    }

    // --- AI Daily Business Assistant ---

    fun generateDailySummary(snapshot: String) {
        viewModelScope.launch {
            _dailySummaryState.value = AiTaskState.Loading
            try {
                val result = aiAssistant.generateDailySummary(snapshot)
                _dailySummaryState.value = AiTaskState.Success(result)
                repo.logAiAction(
                    currentUserId,
                    AiActionLog(
                        actionType = AiActionType.DAILY_SUMMARY.name,
                        promptSummary = "Generate grounded daily business summary",
                        responseSummary = result.overview,
                        modelUsed = result.modelUsed,
                        humanConfirmed = true,
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Daily summary timed out", e)
                _dailySummaryState.value = AiTaskState.Error("Summary request timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily summary failed", e)
                _dailySummaryState.value = AiTaskState.Error(e.localizedMessage ?: "AI summary failed.")
            }
        }
    }

    fun askGroundedQuestion(question: String, snapshot: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _chatMessages.value = _chatMessages.value + AiChatMessage("user", trimmed)
            _qaState.value = AiTaskState.Loading
            try {
                val (reply, modelUsed) = aiAssistant.askGroundedQuestion(
                    question = trimmed,
                    minimalAuthorizedSnapshot = snapshot,
                    history = _chatMessages.value.dropLast(1),
                    onPartial = { partial ->
                        _qaState.value = AiTaskState.Streaming(partial)
                    },
                )
                if (reply.isBlank()) {
                    _qaState.value = AiTaskState.Error("AI returned an empty answer.")
                } else {
                    _chatMessages.value = _chatMessages.value + AiChatMessage("model", reply)
                    _qaState.value = AiTaskState.Success(reply)
                    repo.logAiAction(
                        currentUserId,
                        AiActionLog(
                            actionType = AiActionType.GROUNDED_QA.name,
                            promptSummary = trimmed,
                            responseSummary = reply,
                            modelUsed = modelUsed,
                            humanConfirmed = true,
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Grounded Q&A timed out", e)
                _qaState.value = AiTaskState.Error("Answer timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Grounded Q&A failed", e)
                _qaState.value = AiTaskState.Error(e.localizedMessage ?: "Could not answer question.")
            }
        }
    }

    fun clearChat() {
        _chatMessages.value = emptyList()
        _qaState.value = AiTaskState.Idle
    }

    // --- Advanced Document Intelligence ---

    fun runDocumentIntelligence(
        extractedText: String,
        customers: List<Customer>,
        policies: List<Policy>,
    ) {
        if (extractedText.isBlank()) {
            _docIntelState.value = AiTaskState.Error("No OCR text available to analyze.")
            return
        }
        viewModelScope.launch {
            _docIntelState.value = AiTaskState.Loading
            val customersSummary = customers.take(40).joinToString("\n") {
                "${it.fullName} | ${it.mobile.takeLast(4).ifBlank { "no-mobile" }}"
            }
            val policiesSummary = policies.take(50).joinToString("\n") {
                "${it.policyNumber} | ${it.planName} | INR ${it.premiumAmount} | SA ${it.sumAssured} | ${it.customerNameSnapshot}"
            }
            try {
                val result = aiAssistant.analyzeDocumentIntelligence(
                    extractedText = extractedText,
                    existingCustomersSummary = customersSummary,
                    existingPoliciesSummary = policiesSummary,
                )
                _docIntelState.value = AiTaskState.Success(result)
                repo.logAiAction(
                    currentUserId,
                    AiActionLog(
                        actionType = AiActionType.DOC_INTELLIGENCE.name,
                        promptSummary = "Analyze scanned document text for classification & conflicts",
                        responseSummary = "Suggested ${result.suggestedDocType}; client=${result.suggestedCustomerMatch}; policy=${result.suggestedPolicyMatch}; conflicts=${result.detectedConflicts.size}",
                        modelUsed = result.modelUsed,
                        humanConfirmed = false,
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Doc intelligence timed out", e)
                _docIntelState.value = AiTaskState.Error("Document analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Doc intelligence failed", e)
                _docIntelState.value = AiTaskState.Error(e.localizedMessage ?: "Document intelligence failed.")
            }
        }
    }

    fun resetDocIntelligence() {
        _docIntelState.value = AiTaskState.Idle
    }

    fun recordAiSuggestionDecision(summary: String, accepted: Boolean) {
        viewModelScope.launch {
            repo.logAiAction(
                currentUserId,
                AiActionLog(
                    actionType = if (accepted) AiActionType.SUGGESTION_ACCEPTED.name else AiActionType.SUGGESTION_DISMISSED.name,
                    promptSummary = "Human review decision",
                    responseSummary = summary,
                    modelUsed = "human-review",
                    humanConfirmed = true,
                )
            )
        }
    }

    // --- Family Groups ---

    fun saveFamilyGroup(group: FamilyGroup, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.saveFamilyGroup(currentUserId, group)
                .onSuccess {
                    emitMessage(if (group.id.isBlank()) "Family group created." else "Family group updated.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    // --- Servicing Trackers ---

    fun saveServicingCase(item: ServicingCase, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.saveServicingCase(currentUserId, item)
                .onSuccess {
                    emitMessage(if (item.id.isBlank()) "Servicing tracker added." else "Servicing tracker updated.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    // --- Commissions ---

    fun saveCommissionConfig(config: CommissionConfig, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.saveCommissionConfig(currentUserId, config)
                .onSuccess {
                    emitMessage("Commission rate table saved.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    fun saveCommissionEntry(entry: CommissionEntry, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.saveCommissionEntry(currentUserId, entry)
                .onSuccess {
                    emitMessage("Actual commission credited entry logged.")
                    onSaved()
                }
                .onFailure { emitMessage(it.message ?: friendlyFirestoreMessage(it)) }
            _isBusy.value = false
        }
    }

    suspend fun wipePhase3Data() {
        repo.deleteAllPhase3Data(currentUserId)
    }

    companion object {
        private const val TAG = "Phase3ViewModel"
    }
}
