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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AgentTask
import com.example.data.model.ContactMode
import com.example.data.model.Customer
import com.example.data.model.Policy
import com.example.data.model.Reminder
import com.example.data.model.ReminderStatus
import com.example.data.model.ScannedDocument
import com.example.data.model.UiState
import com.example.data.util.Formatters
import com.example.ui.components.ElevatedLedgerCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.InfoBanner
import com.example.ui.components.PolicyStatusBadge
import com.example.ui.components.ReminderStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoDataStyle

@Composable
fun CustomersListScreen(
    customersState: UiState<List<Customer>>,
    policiesState: UiState<List<Policy>>,
    onCustomerClick: (String) -> Unit,
    onAddCustomer: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }

    val customers = (customersState as? UiState.Success)?.data.orEmpty()
    val policies = (policiesState as? UiState.Success)?.data.orEmpty()
    val policyCountByCustomer = remember(policies) {
        policies.groupingBy { it.customerId }.eachCount()
    }

    val filtered = remember(customers, query, showArchived) {
        val q = query.trim().lowercase()
        customers.filter { c ->
            c.archived == showArchived && (
                q.isEmpty() ||
                    c.fullName.lowercase().contains(q) ||
                    c.mobile.lowercase().contains(q) ||
                    c.email.lowercase().contains(q)
                )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddCustomer,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add client")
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
            Text(
                text = "Clients",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "${customers.count { !it.archived }} active • ${customers.count { it.archived }} archived",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search name, mobile or email") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_search_input"),
            )
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showArchived,
                    onClick = { showArchived = false },
                    label = { Text("Active") },
                    modifier = Modifier.testTag("filter_active_customers"),
                )
                FilterChip(
                    selected = showArchived,
                    onClick = { showArchived = true },
                    label = { Text("Archived") },
                    modifier = Modifier.testTag("filter_archived_customers"),
                )
            }
            Spacer(Modifier.height(10.dp))

            when (customersState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> ErrorStateBanner(customersState.message)
                is UiState.Success -> {
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            icon = Icons.Outlined.Groups,
                            title = if (showArchived) "No archived clients" else "No clients found",
                            description = if (query.isBlank()) {
                                "Tap + to create your first client profile with contact preferences and consent tracking."
                            } else {
                                "Try a different name or phone number."
                            },
                            action = if (!showArchived && query.isBlank()) {
                                {
                                    Button(onClick = onAddCustomer) {
                                        Text("Add first client")
                                    }
                                }
                            } else null,
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(filtered, key = { it.id }) { customer ->
                                val count = policyCountByCustomer[customer.id] ?: 0
                                ElevatedLedgerCard(
                                    onClick = { onCustomerClick(customer.id) },
                                    modifier = Modifier.testTag("customer_card_${customer.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = customer.fullName.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = customer.fullName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = customer.mobile.ifBlank { customer.email.ifBlank { "No contact details" } },
                                                style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (!customer.consentCaptured) {
                                                Spacer(Modifier.height(4.dp))
                                                StatusPill(
                                                    label = "Consent Pending",
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                )
                                            }
                                        }
                                        StatusPill(
                                            label = "$count ${if (count == 1) "Policy" else "Policies"}",
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customer: Customer?,
    policies: List<Policy>,
    documents: List<ScannedDocument>,
    reminders: List<Reminder>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onAddPolicy: () -> Unit,
    onOpenPolicy: (String) -> Unit,
    onMessageClient: () -> Unit = {},
    onCreateTask: (AgentTask) -> Unit = {},
) {
    var showTaskDialog by remember { mutableStateOf(false) }
    if (showTaskDialog && customer != null) {
        CreateTaskDialog(
            initialCustomerId = customer.id,
            initialCustomerName = customer.fullName,
            onDismiss = { showTaskDialog = false },
            onSave = { task ->
                showTaskDialog = false
                onCreateTask(task)
            },
        )
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(customer?.fullName ?: "Client Profile", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (customer != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_customer_button")) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit client")
                        }
                        IconButton(onClick = onToggleArchive, modifier = Modifier.testTag("archive_customer_button")) {
                            Icon(
                                if (customer.archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                contentDescription = if (customer.archived) "Restore client" else "Archive client",
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        }
    ) { innerPadding ->
        if (customer == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Text("Client record not found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }

        val today = Formatters.todayIso()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                ElevatedLedgerCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusPill(
                                label = if (customer.archived) "Archived" else "Active",
                                containerColor = if (customer.archived) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = if (customer.archived) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            StatusPill(
                                label = if (customer.consentCaptured) "Consent Recorded" else "Consent Pending",
                                containerColor = if (customer.consentCaptured) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (customer.consentCaptured) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        if (customer.dob.isNotBlank()) {
                            DetailRow(Icons.Outlined.VerifiedUser, "Date of Birth", Formatters.displayDate(customer.dob))
                        }
                        if (customer.anniversaryDate.isNotBlank()) {
                            DetailRow(Icons.Outlined.Cake, "Anniversary", Formatters.displayDate(customer.anniversaryDate))
                        }
                        if (customer.mobile.isNotBlank()) {
                            DetailRow(Icons.Outlined.Phone, "Mobile", customer.mobile)
                        }
                        if (customer.email.isNotBlank()) {
                            DetailRow(Icons.Outlined.Email, "Email", customer.email)
                        }
                        if (customer.address.isNotBlank()) {
                            DetailRow(Icons.Outlined.LocationOn, "Address", customer.address)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (customer.optedOutAll) {
                                StatusPill(
                                    label = "Opted Out of Messages",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            } else {
                                StatusPill(
                                    label = if (customer.whatsappOptIn) "WhatsApp Opt-in" else "No WA Opt-in",
                                    containerColor = if (customer.whatsappOptIn) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (customer.whatsappOptIn) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                StatusPill(
                                    label = if (customer.smsOptIn) "SMS Opt-in" else "No SMS Opt-in",
                                    containerColor = if (customer.smsOptIn) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (customer.smsOptIn) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = "Preferred contact: ${customer.contactModeEnum.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (customer.consentNotes.isNotBlank()) {
                            InfoBanner(text = "Consent: ${customer.consentNotes}")
                        }
                        if (customer.notes.isNotBlank()) {
                            Text(
                                text = customer.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onMessageClient,
                                enabled = !customer.optedOutAll,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("customer_message_button"),
                            ) {
                                Icon(Icons.Outlined.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Message")
                            }
                            OutlinedButton(
                                onClick = { showTaskDialog = true },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("customer_add_task_button"),
                            ) {
                                Icon(Icons.Outlined.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Task")
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Linked Policies (${policies.size})",
                    action = {
                        OutlinedButton(onClick = onAddPolicy, modifier = Modifier.testTag("add_policy_for_customer")) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Policy")
                        }
                    }
                )
            }
            if (policies.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Policy,
                        title = "No policies linked yet",
                        description = "One client can hold multiple policies. Add one manually or via Scan.",
                    )
                }
            } else {
                items(policies, key = { it.id }) { p ->
                    ElevatedLedgerCard(onClick = { onOpenPolicy(p.id) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.planName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "#${p.policyNumber} • ${Formatters.formatInr(p.premiumAmount)} (${p.frequencyEnum.label})",
                                    style = MonoDataStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Next due: ${Formatters.displayDate(p.nextDueDate)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            PolicyStatusBadge(p.statusEnum)
                        }
                    }
                }
            }

            item { SectionHeader(title = "Uploaded Documents (${documents.size})") }
            if (documents.isEmpty()) {
                item {
                    ElevatedLedgerCard {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(10.dp))
                            Text("No proposal or policy documents linked.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(documents, key = { it.id }) { d ->
                    ElevatedLedgerCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(d.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${d.docTypeEnum.label} • ${d.ocrStatusEnum.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (d.uncertainFields.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Review needed: ${d.uncertainFields.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            item { SectionHeader(title = "Upcoming Tasks (${reminders.count { it.statusEnum == ReminderStatus.PENDING || it.statusEnum == ReminderStatus.POSTPONED }})") }
            if (reminders.isEmpty()) {
                item {
                    ElevatedLedgerCard {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(10.dp))
                            Text("No reminders linked to this client.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                items(reminders.take(5), key = { it.id }) { r ->
                    val eff = r.postponedUntil.ifBlank { r.dueDate }
                    ElevatedLedgerCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Due ${Formatters.displayDate(eff)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            ReminderStatusBadge(r.statusEnum, isOverdue = eff < today && r.statusEnum == ReminderStatus.PENDING)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerFormScreen(
    existing: Customer?,
    isBusy: Boolean,
    findDuplicates: (name: String, mobile: String, excludeId: String) -> List<Customer>,
    onBack: () -> Unit,
    onSave: (Customer) -> Unit,
) {
    var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
    var dob by remember(existing) { mutableStateOf(existing?.dob ?: "") }
    var anniversaryDate by remember(existing) { mutableStateOf(existing?.anniversaryDate ?: "") }
    var mobile by remember(existing) { mutableStateOf(existing?.mobile ?: "") }
    var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
    var address by remember(existing) { mutableStateOf(existing?.address ?: "") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var consentCaptured by remember(existing) { mutableStateOf(existing?.consentCaptured ?: false) }
    var consentNotes by remember(existing) { mutableStateOf(existing?.consentNotes ?: "") }
    var whatsappOptIn by remember(existing) { mutableStateOf(existing?.whatsappOptIn ?: false) }
    var smsOptIn by remember(existing) { mutableStateOf(existing?.smsOptIn ?: false) }
    var optedOutAll by remember(existing) { mutableStateOf(existing?.optedOutAll ?: false) }
    var contactMode by remember(existing) { mutableStateOf(existing?.contactModeEnum ?: ContactMode.CALL) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val duplicates = remember(fullName, mobile, existing?.id) {
        findDuplicates(fullName, mobile, existing?.id ?: "")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Add Client" else "Edit Client") },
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

            if (duplicates.isNotEmpty() && existing == null) {
                InfoBanner(
                    text = "Possible match found: ${duplicates.joinToString { it.fullName }}. Verify before creating a duplicate profile.",
                    isWarning = true,
                )
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; validationError = null },
                label = { Text("Full Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("customer_name_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dob,
                    onValueChange = { dob = it; validationError = null },
                    label = { Text("DOB (YYYY-MM-DD)") },
                    placeholder = { Text("1988-07-24") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = anniversaryDate,
                    onValueChange = { anniversaryDate = it; validationError = null },
                    label = { Text("Anniversary (YYYY-MM-DD)") },
                    placeholder = { Text("2015-11-12") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = mobile,
                onValueChange = { mobile = it },
                label = { Text("Mobile Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("customer_mobile_input"),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email Address") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Address") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Preferred Contact Mode", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ContactMode.entries.forEach { mode ->
                    FilterChip(
                        selected = contactMode == mode,
                        onClick = { contactMode = mode },
                        label = { Text(mode.label.substringBefore(" ")) },
                    )
                }
            }

            ElevatedLedgerCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Client Consent Captured", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Collect only necessary personal details with permission.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = consentCaptured, onCheckedChange = { consentCaptured = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("WhatsApp messaging opt-in", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = whatsappOptIn, onCheckedChange = { whatsappOptIn = it }, enabled = !optedOutAll)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("SMS (DLT) messaging opt-in", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = smsOptIn, onCheckedChange = { smsOptIn = it }, enabled = !optedOutAll)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Stop all messages (Opt-out)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Switch(checked = optedOutAll, onCheckedChange = { optedOutAll = it; if (it) { whatsappOptIn = false; smsOptIn = false } })
                    }
                    OutlinedTextField(
                        value = consentNotes,
                        onValueChange = { consentNotes = it },
                        label = { Text("Consent / Preference Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Private Agent Notes") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val trimmedName = fullName.trim()
                    when {
                        trimmedName.isEmpty() -> validationError = "Full name is required."
                        dob.isNotBlank() && !Formatters.isValidIsoDate(dob.trim()) ->
                            validationError = "Enter DOB in YYYY-MM-DD format or leave blank."
                        anniversaryDate.isNotBlank() && !Formatters.isValidIsoDate(anniversaryDate.trim()) ->
                            validationError = "Enter anniversary date in YYYY-MM-DD format or leave blank."
                        email.isNotBlank() && !email.contains("@") ->
                            validationError = "Enter a valid email address or leave blank."
                        else -> onSave(
                            Customer(
                                id = existing?.id ?: "",
                                userId = existing?.userId ?: "",
                                fullName = trimmedName,
                                dob = dob.trim(),
                                anniversaryDate = anniversaryDate.trim(),
                                mobile = mobile.trim(),
                                email = email.trim(),
                                address = address.trim(),
                                notes = notes.trim(),
                                consentCaptured = consentCaptured,
                                consentNotes = consentNotes.trim(),
                                whatsappOptIn = whatsappOptIn && !optedOutAll,
                                smsOptIn = smsOptIn && !optedOutAll,
                                optedOutAll = optedOutAll,
                                preferredContactMode = contactMode.name,
                                archived = existing?.archived ?: false,
                            )
                        )
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_customer_button"),
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(if (existing == null) "Save Client" else "Update Client")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
