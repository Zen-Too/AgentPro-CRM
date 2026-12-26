package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.data.model.Customer
import com.example.data.model.Lead
import com.example.data.model.LeadStage
import com.example.data.model.TaskPriority
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainerDark
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BurnishedGoldDark
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.MonoDataStyle

@Composable
fun LeadsListScreen(
    leadsState: UiState<List<Lead>>,
    onLeadClick: (String) -> Unit,
    onAddLead: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedStage by remember { mutableStateOf<LeadStage?>(null) }
    var selectedPriority by remember { mutableStateOf<TaskPriority?>(null) }
    var onlyOverdue by remember { mutableStateOf(false) }

    val leads = (leadsState as? UiState.Success)?.data.orEmpty()
    val today = remember { Formatters.todayIso() }

    val overdueCount = remember(leads, today) {
        leads.count {
            it.stageEnum !in listOf(LeadStage.CONVERTED, LeadStage.NOT_INTERESTED) &&
                Formatters.isValidIsoDate(it.nextFollowUpDate) &&
                it.nextFollowUpDate < today
        }
    }
    val upcomingCount = remember(leads, today) {
        leads.count {
            it.stageEnum !in listOf(LeadStage.CONVERTED, LeadStage.NOT_INTERESTED) &&
                Formatters.isValidIsoDate(it.nextFollowUpDate) &&
                it.nextFollowUpDate >= today
        }
    }

    val filtered = remember(leads, query, selectedStage, selectedPriority, onlyOverdue, today) {
        val q = query.trim().lowercase()
        leads.filter { l ->
            val stageOk = selectedStage == null || l.stageEnum == selectedStage
            val priorityOk = selectedPriority == null || l.priorityEnum == selectedPriority
            val overdueOk = !onlyOverdue || (
                l.stageEnum !in listOf(LeadStage.CONVERTED, LeadStage.NOT_INTERESTED) &&
                    Formatters.isValidIsoDate(l.nextFollowUpDate) &&
                    l.nextFollowUpDate < today
                )
            val queryOk = q.isEmpty() ||
                l.fullName.lowercase().contains(q) ||
                l.mobile.lowercase().contains(q) ||
                l.source.lowercase().contains(q)
            stageOk && priorityOk && overdueOk && queryOk
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddLead,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_lead_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add lead")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Text("Lead Pipeline", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "${leads.size} total • $overdueCount overdue • $upcomingCount upcoming",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search lead name, mobile or source") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().testTag("lead_search_input"),
            )
            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = onlyOverdue,
                        onClick = { onlyOverdue = !onlyOverdue },
                        label = { Text("Overdue ($overdueCount)") },
                        modifier = Modifier.testTag("lead_filter_overdue"),
                    )
                }
                item {
                    FilterChip(
                        selected = selectedStage == null && !onlyOverdue,
                        onClick = { selectedStage = null; onlyOverdue = false },
                        label = { Text("All Stages") },
                    )
                }
                items(LeadStage.entries) { stage ->
                    FilterChip(
                        selected = selectedStage == stage,
                        onClick = { selectedStage = if (selectedStage == stage) null else stage },
                        label = { Text(stage.label) },
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskPriority.entries) { p ->
                    FilterChip(
                        selected = selectedPriority == p,
                        onClick = { selectedPriority = if (selectedPriority == p) null else p },
                        label = { Text("${p.label} priority") },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            when (leadsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> ErrorStateBanner(leadsState.message)
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.WorkOutline,
                            title = "No leads match these filters",
                            description = "Track prospects across stages from New Lead to Proposal Submitted, then convert them to clients in one tap.",
                            action = {
                                Button(onClick = onAddLead) { Text("Add lead") }
                            }
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(filtered, key = { it.id }) { lead ->
                                val isOverdue = lead.stageEnum !in listOf(LeadStage.CONVERTED, LeadStage.NOT_INTERESTED) &&
                                    Formatters.isValidIsoDate(lead.nextFollowUpDate) &&
                                    lead.nextFollowUpDate < today
                                ElevatedLedgerCard(
                                    onClick = { onLeadClick(lead.id) },
                                    modifier = Modifier.testTag("lead_card_${lead.id}"),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = lead.fullName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            LeadStageBadge(lead.stageEnum)
                                        }
                                        Text(
                                            text = listOfNotNull(
                                                lead.mobile.ifBlank { null },
                                                lead.source.ifBlank { null },
                                            ).joinToString(" • ").ifBlank { "No contact details yet" },
                                            style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            PriorityBadge(lead.priorityEnum)
                                            Text(
                                                text = if (lead.nextFollowUpDate.isBlank()) "No follow-up"
                                                else "${if (isOverdue) "Overdue • " else "Follow-up • "}${Formatters.displayDate(lead.nextFollowUpDate)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeadDetailScreen(
    lead: Lead?,
    customers: List<Customer>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onChangeStage: (LeadStage) -> Unit,
    onAddInteraction: (String) -> Unit,
    onConvertToCustomer: (existingCustomerId: String?) -> Unit,
    onOpenCustomer: (String) -> Unit,
) {
    var interactionNote by remember { mutableStateOf("") }
    var showConvertDialog by remember { mutableStateOf(false) }

    val matchingCustomers = remember(lead, customers) {
        if (lead == null) emptyList()
        else {
            val m = lead.mobile.filter(Char::isDigit).takeLast(10)
            val n = lead.fullName.trim().lowercase()
            customers.filter { c ->
                (m.length >= 8 && c.mobile.filter(Char::isDigit).endsWith(m)) ||
                    (n.isNotEmpty() && c.fullName.trim().lowercase() == n)
            }
        }
    }

    if (showConvertDialog && lead != null) {
        AlertDialog(
            onDismissRequest = { showConvertDialog = false },
            title = { Text(if (matchingCustomers.isNotEmpty()) "Possible existing client found" else "Convert lead to client?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (matchingCustomers.isNotEmpty()) {
                        Text(
                            "To avoid duplicate records, choose whether to link this lead to an existing client or create a new profile:",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        matchingCustomers.forEach { c ->
                            OutlinedButton(
                                onClick = { showConvertDialog = false; onConvertToCustomer(c.id) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Link to ${c.fullName} (${c.mobile.ifBlank { "no mobile" }})")
                            }
                        }
                    } else {
                        Text(
                            "Creates a new client profile pre-filled with ${lead.fullName}'s details and marks this lead as Converted.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showConvertDialog = false; onConvertToCustomer(null) }) {
                    Text(if (matchingCustomers.isNotEmpty()) "Create New Anyway" else "Convert Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConvertDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(lead?.fullName ?: "Lead Details", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (lead != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_lead_button")) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit lead")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        }
    ) { innerPadding ->
        if (lead == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("Lead not found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }

        val today = Formatters.todayIso()
        val isOverdue = lead.stageEnum !in listOf(LeadStage.CONVERTED, LeadStage.NOT_INTERESTED) &&
            Formatters.isValidIsoDate(lead.nextFollowUpDate) && lead.nextFollowUpDate < today

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 36.dp),
        ) {
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LeadStageBadge(lead.stageEnum)
                            PriorityBadge(lead.priorityEnum)
                        }
                        if (lead.mobile.isNotBlank()) {
                            LeadInfoRow(Icons.Outlined.Phone, "Mobile", lead.mobile)
                        }
                        if (lead.email.isNotBlank()) {
                            LeadInfoRow(Icons.Outlined.Email, "Email", lead.email)
                        }
                        LeadInfoRow(
                            Icons.Outlined.CalendarToday,
                            "Next Follow-up",
                            if (lead.nextFollowUpDate.isBlank()) "Not scheduled"
                            else Formatters.displayDate(lead.nextFollowUpDate) + if (isOverdue) " (Overdue)" else "",
                        )
                        if (lead.source.isNotBlank()) {
                            Text("Source: ${lead.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (lead.assignedAgentName.isNotBlank()) {
                            Text("Assigned advisor: ${lead.assignedAgentName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (lead.notes.isNotBlank()) {
                            Text(lead.notes, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item {
                if (lead.stageEnum == LeadStage.CONVERTED && lead.convertedCustomerId.isNotBlank()) {
                    Button(
                        onClick = { onOpenCustomer(lead.convertedCustomerId) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_converted_customer"),
                    ) {
                        Text("Open Converted Client Profile →")
                    }
                } else {
                    Button(
                        onClick = { showConvertDialog = true },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("convert_lead_button"),
                    ) {
                        Icon(Icons.Outlined.PersonAddAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Convert Lead to Client (No Re-entry)")
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Update Stage")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LeadStage.entries.filter { it != LeadStage.CONVERTED }) { stage ->
                            FilterChip(
                                selected = lead.stageEnum == stage,
                                onClick = { onChangeStage(stage) },
                                label = { Text(stage.label) },
                            )
                        }
                    }
                }
            }

            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Timeline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Interaction History", style = MaterialTheme.typography.titleSmall)
                        }
                        OutlinedTextField(
                            value = interactionNote,
                            onValueChange = { interactionNote = it },
                            label = { Text("Log call, meeting or proposal update") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("lead_interaction_input"),
                        )
                        OutlinedButton(
                            onClick = {
                                if (interactionNote.isNotBlank()) {
                                    onAddInteraction(interactionNote.trim())
                                    interactionNote = ""
                                }
                            },
                            enabled = interactionNote.isNotBlank() && !isBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("log_interaction_button"),
                        ) {
                            Text("Add Interaction Note")
                        }
                        if (lead.interactionHistory.isBlank()) {
                            Text("No interactions logged yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            lead.interactionHistory.lines().filter { it.isNotBlank() }.reversed().forEach { entry ->
                                InfoBanner(text = entry)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeadFormScreen(
    existing: Lead?,
    defaultAgentName: String,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (Lead) -> Unit,
) {
    var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
    var mobile by remember(existing) { mutableStateOf(existing?.mobile ?: "") }
    var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
    var source by remember(existing) { mutableStateOf(existing?.source ?: "Referral") }
    var stage by remember(existing) { mutableStateOf(existing?.stageEnum ?: LeadStage.NEW_LEAD) }
    var priority by remember(existing) { mutableStateOf(existing?.priorityEnum ?: TaskPriority.MEDIUM) }
    var nextFollowUpDate by remember(existing) { mutableStateOf(existing?.nextFollowUpDate ?: Formatters.todayIso()) }
    var assignedAgent by remember(existing) { mutableStateOf(existing?.assignedAgentName?.ifBlank { defaultAgentName } ?: defaultAgentName) }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Add Lead" else "Edit Lead") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            validationError?.let { ErrorStateBanner(it) }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; validationError = null },
                label = { Text("Lead Full Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("lead_name_input"),
            )
            OutlinedTextField(
                value = mobile,
                onValueChange = { mobile = it },
                label = { Text("Mobile Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("lead_mobile_input"),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Lead Source") },
                    placeholder = { Text("Referral, Event, Online...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = nextFollowUpDate,
                    onValueChange = { nextFollowUpDate = it; validationError = null },
                    label = { Text("Follow-up (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = assignedAgent,
                onValueChange = { assignedAgent = it },
                label = { Text("Assigned Agent") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Pipeline Stage", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LeadStage.entries) { s ->
                    FilterChip(selected = stage == s, onClick = { stage = s }, label = { Text(s.label) })
                }
            }

            Text("Priority", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskPriority.entries.forEach { p ->
                    FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Discussion Notes") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    when {
                        fullName.isBlank() -> validationError = "Lead full name is required."
                        nextFollowUpDate.isNotBlank() && !Formatters.isValidIsoDate(nextFollowUpDate.trim()) ->
                            validationError = "Use YYYY-MM-DD format for follow-up date."
                        else -> onSave(
                            Lead(
                                id = existing?.id ?: "",
                                userId = existing?.userId ?: "",
                                fullName = fullName.trim(),
                                mobile = mobile.trim(),
                                email = email.trim(),
                                source = source.trim(),
                                stage = stage.name,
                                priority = priority.name,
                                nextFollowUpDate = nextFollowUpDate.trim(),
                                assignedAgentName = assignedAgent.trim(),
                                notes = notes.trim(),
                                interactionHistory = existing?.interactionHistory ?: "",
                                convertedCustomerId = existing?.convertedCustomerId ?: "",
                            )
                        )
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_lead_button"),
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (existing == null) "Save Lead" else "Update Lead")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun LeadStageBadge(stage: LeadStage, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val (bg, fg) = when (stage) {
        LeadStage.CONVERTED ->
            if (dark) EmeraldContainerDark to Color(0xFF8CE6DB) else EmeraldContainerLight to EmeraldVerified
        LeadStage.PROPOSAL_IN_PROGRESS, LeadStage.PROPOSAL_SUBMITTED ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        LeadStage.FOLLOW_UP_REQUIRED ->
            if (dark) AmberContainerDark to BurnishedGoldDark else AmberContainerLight to AmberWarning
        LeadStage.NOT_INTERESTED ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
        else ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    StatusPill(label = stage.label, containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun PriorityBadge(priority: TaskPriority, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val (bg, fg) = when (priority) {
        TaskPriority.URGENT -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        TaskPriority.HIGH ->
            if (dark) AmberContainerDark to BurnishedGoldDark else AmberContainerLight to AmberWarning
        TaskPriority.MEDIUM -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        TaskPriority.LOW -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusPill(label = priority.label, containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
private fun LeadInfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
